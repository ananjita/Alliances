package org.alliances.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/posts")
public class PostController {
    private final JdbcTemplate db; private final TokenService tokens;
    public PostController(JdbcTemplate db,TokenService tokens){this.db=db;this.tokens=tokens;}
    public record NewPost(@NotBlank @Size(max=160) String type,@NotBlank @Size(max=160) String title,
        @NotBlank @Size(max=3000) String body,@Size(max=40) String kind,Integer teamSize,
        @Size(max=500) String linkUrl,@Size(max=1000) String mediaUrl,LocalDate deadline,List<String> skills){}
    public record NewRequest(@Size(max=1000) String note){}

    @GetMapping
    List<Map<String,Object>> list(@RequestHeader("Authorization") String auth,@RequestParam(required=false) String type){
        tokens.userId(auth);
        String sql="SELECT p.id,p.author_id,p.post_type,p.title,p.body,p.status,p.created_at,p.deadline,pd.opportunity_kind,pd.team_size,pd.link_url,u.name,u.username,u.role,u.department,(SELECT sm.media_url FROM showcase_media sm WHERE sm.post_id=p.id ORDER BY sm.position LIMIT 1) AS media_url " +
            "FROM content_posts p JOIN users u ON u.id=p.author_id LEFT JOIN post_details pd ON pd.post_id=p.id WHERE p.status='OPEN'";
        List<Map<String,Object>> rows=type==null?db.queryForList(sql+" ORDER BY p.created_at DESC"):db.queryForList(sql+" AND p.post_type=? ORDER BY p.created_at DESC",type.toUpperCase());
        rows.forEach(r->r.put("skills",db.queryForList("SELECT skill FROM post_skills WHERE post_id=? ORDER BY skill",String.class,r.get("id"))));
        return rows;
    }

    @GetMapping("/mine")
    List<Map<String,Object>> mine(@RequestHeader("Authorization") String auth){
        long user=tokens.userId(auth);String sql="SELECT p.id,p.author_id,p.post_type,p.title,p.body,p.status,p.created_at,p.deadline,pd.opportunity_kind,pd.team_size,pd.link_url,u.name,u.username,u.role,u.department,(SELECT sm.media_url FROM showcase_media sm WHERE sm.post_id=p.id ORDER BY sm.position LIMIT 1) AS media_url FROM content_posts p JOIN users u ON u.id=p.author_id LEFT JOIN post_details pd ON pd.post_id=p.id WHERE p.author_id=? ORDER BY p.created_at DESC";
        List<Map<String,Object>> rows=db.queryForList(sql,user);rows.forEach(r->r.put("skills",db.queryForList("SELECT skill FROM post_skills WHERE post_id=? ORDER BY skill",String.class,r.get("id"))));return rows;
    }

    @PostMapping
    @Transactional
    Map<String,Object> create(@RequestHeader("Authorization") String auth,@Valid @RequestBody NewPost p){
        long user=tokens.userId(auth);String type=p.type().toUpperCase();
        Set<String> allowed=Set.of("TEAMUP","RESEARCH","MENTORSHIP_NEED","IDEA","SURVEY","SHOWCASE");
        if(!allowed.contains(type))throw new ApiError(400,"INVALID_TYPE","Choose a supported Alliances module.");
        if(type.equals("SURVEY"))throw new ApiError(400,"USE_SURVEY_ROUTE","Create surveys through /api/surveys so question data is stored with the post.");
        if(p.teamSize()!=null&&(p.teamSize()<1||p.teamSize()>100))throw new ApiError(400,"INVALID_TEAM_SIZE","Team size must be between 1 and 100.");
        if(p.kind()!=null){Set<String> kinds=type.equals("TEAMUP")?Set.of("STUDENT_IDEA","TEACHER_OPPORTUNITY"):type.equals("RESEARCH")?Set.of("STUDENT_IDEA","TEACHER_OPPORTUNITY","RESEARCH","PATENT"):Set.of();if(!kinds.contains(p.kind().toUpperCase()))throw new ApiError(400,"INVALID_KIND","Unsupported opportunity kind for this module.");}
        if(!validUrl(p.linkUrl())||!validUrl(p.mediaUrl()))throw new ApiError(400,"INVALID_URL","Links must begin with http:// or https://.");
        if("TEACHER_OPPORTUNITY".equalsIgnoreCase(p.kind())){
            String role=db.queryForObject("SELECT role FROM users WHERE id=?",String.class,user);
            if(!"TEACHER".equals(role))throw new ApiError(403,"TEACHER_ONLY","Only teacher accounts can publish a teacher opportunity.");
        }
        if(p.skills()!=null&&(p.skills().size()>20||p.skills().stream().filter(Objects::nonNull).anyMatch(s->s.length()>60)))throw new ApiError(400,"INVALID_SKILLS","Use up to 20 skills, each no longer than 60 characters.");
        if(p.deadline()!=null&&p.deadline().isBefore(LocalDate.now()))throw new ApiError(400,"INVALID_DEADLINE","The deadline must be today or later.");
        long id=SqlIds.insert(db,"INSERT INTO content_posts(author_id,post_type,title,body,deadline) VALUES(?,?,?,?,?)",user,type,p.title().trim(),p.body().trim(),p.deadline());
        if(p.kind()!=null||p.teamSize()!=null||p.linkUrl()!=null)
            db.update("INSERT INTO post_details(post_id,opportunity_kind,team_size,link_url) VALUES(?,?,?,?)",id,p.kind()==null?null:p.kind().toUpperCase(),p.teamSize(),p.linkUrl());
        if(type.equals("SHOWCASE")&&p.mediaUrl()!=null&&!p.mediaUrl().isBlank())db.update("INSERT INTO showcase_media(post_id,media_url,position) VALUES(?,?,0)",id,p.mediaUrl().trim());
        if(p.skills()!=null)for(String s:new LinkedHashSet<>(p.skills()))if(s!=null&&!s.isBlank())db.update("INSERT IGNORE INTO post_skills(post_id,skill) VALUES(?,?)",id,s.trim());
        return Map.of("id",id,"type",type,"status","OPEN");
    }
    private boolean validUrl(String value){return value==null||value.isBlank()||value.matches("(?i)^https?://[^\\s]+$");}

    @PostMapping("/{postId}/requests")
    @Transactional
    Map<String,Object> request(@RequestHeader("Authorization") String auth,@PathVariable long postId,@Valid @RequestBody(required=false) NewRequest body){
        long user=tokens.userId(auth);var posts=db.query("SELECT author_id,status,post_type FROM content_posts WHERE id=?",(r,n)->new Object[]{r.getLong(1),r.getString(2),r.getString(3)},postId);
        if(posts.isEmpty())throw new ApiError(404,"POST_NOT_FOUND","This post no longer exists.");Object[] p=posts.get(0);
        if(((Number)p[0]).longValue()==user)throw new ApiError(400,"OWN_POST","You cannot request to join your own post.");
        if(!"OPEN".equals(p[1])||!("TEAMUP".equals(p[2])||"RESEARCH".equals(p[2])))throw new ApiError(409,"NOT_OPEN","This post is not accepting team requests.");
        if(Boolean.TRUE.equals(db.queryForObject("SELECT deadline IS NOT NULL AND deadline<CURRENT_DATE FROM content_posts WHERE id=?",Boolean.class,postId)))throw new ApiError(409,"DEADLINE_PASSED","The deadline has passed.");
        var prior=db.query("SELECT id,status FROM join_requests WHERE post_id=? AND requester_id=?",(r,n)->new Object[]{r.getLong(1),r.getString(2)},postId,user);
        if(prior.isEmpty()){try{db.update("INSERT INTO join_requests(post_id,requester_id,note) VALUES(?,?,?)",postId,user,body==null?null:body.note());}catch(org.springframework.dao.DuplicateKeyException e){throw new ApiError(409,"REQUEST_EXISTS","You already requested to join this post.");}}
        else if("WITHDRAWN".equals(prior.get(0)[1]))db.update("UPDATE join_requests SET note=?,status='PENDING',created_at=CURRENT_TIMESTAMP,decided_at=NULL,response_note=NULL,sys_note=NULL WHERE id=?",body==null?null:body.note(),prior.get(0)[0]);
        else throw new ApiError(409,"REQUEST_EXISTS","This request already has a status in My Requests.");
        db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT author_id,?,?, 'JOIN_REQUEST',? FROM content_posts WHERE id=?",user,postId,"Someone requested to join your post.",postId);
        return Map.of("status","PENDING");
    }

    @GetMapping("/requests")
    List<Map<String,Object>> requests(@RequestHeader("Authorization") String auth,@RequestParam(defaultValue="sent") String direction){
        long user=tokens.userId(auth);boolean received=direction.equalsIgnoreCase("received");
        String sql="SELECT r.id,r.post_id,r.requester_id,r.note,r.status,r.created_at,p.title,p.author_id,u.name requester_name,u.role requester_role,u.department requester_department,au.name author_name,au.role author_role,au.department author_department " +
          "FROM join_requests r JOIN content_posts p ON p.id=r.post_id JOIN users u ON u.id=r.requester_id JOIN users au ON au.id=p.author_id WHERE "+(received?"p.author_id=?":"r.requester_id=?")+" ORDER BY r.created_at DESC";
        return db.queryForList(sql,user);
    }

    @PostMapping("/requests/{requestId}/{decision}")
    @Transactional
    Map<String,String> decide(@RequestHeader("Authorization") String auth,@PathVariable long requestId,@PathVariable String decision){
        long owner=tokens.userId(auth);if(!Set.of("accept","reject").contains(decision))throw new ApiError(404,"NOT_FOUND","Unknown action.");
        var row=db.query("SELECT r.status,p.author_id,r.post_id,r.requester_id,p.title FROM join_requests r JOIN content_posts p ON p.id=r.post_id WHERE r.id=?",(r,n)->new Object[]{r.getString(1),r.getLong(2),r.getLong(3),r.getLong(4),r.getString(5)},requestId);
        if(row.isEmpty())throw new ApiError(404,"REQUEST_NOT_FOUND","Request not found.");
        if(((Number)row.get(0)[1]).longValue()!=owner)throw new ApiError(403,"NOT_OWNER","Only the person who posted can review requests.");
        if(!"PENDING".equals(row.get(0)[0]))throw new ApiError(409,"ALREADY_DECIDED","This request has already been decided.");
        String status=decision.equals("accept")?"ACCEPTED":"REJECTED";
        db.update("UPDATE join_requests SET status=?,decided_at=CURRENT_TIMESTAMP WHERE id=?",status,requestId);
        db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT requester_id,?,?,?,? FROM join_requests WHERE id=?",owner,((Number)row.get(0)[2]).longValue(),"REQUEST_"+status,"Your request was "+status.toLowerCase()+".",requestId);
        if(status.equals("ACCEPTED")){
            long postId=((Number)row.get(0)[2]).longValue(), requester=((Number)row.get(0)[3]).longValue();
            db.update("INSERT IGNORE INTO conversations(post_id,owner_id,title) VALUES(?,?,?)",postId,owner,row.get(0)[4]+" team");
            Long conversation=db.queryForObject("SELECT id FROM conversations WHERE post_id=?",Long.class,postId);
            db.update("INSERT IGNORE INTO conversation_members(conversation_id,user_id) VALUES(?,?)",conversation,owner);
            db.update("INSERT IGNORE INTO conversation_members(conversation_id,user_id) VALUES(?,?)",conversation,requester);
        }
        return Map.of("status",status);
    }

    @DeleteMapping("/requests/{requestId}")
    Map<String,String> withdraw(@RequestHeader("Authorization") String auth,@PathVariable long requestId){long user=tokens.userId(auth);var r=db.query("SELECT requester_id,status FROM join_requests WHERE id=?",(x,n)->new Object[]{x.getLong(1),x.getString(2)},requestId);if(r.isEmpty())throw new ApiError(404,"REQUEST_NOT_FOUND","Request not found.");if(((Number)r.get(0)[0]).longValue()!=user)throw new ApiError(403,"NOT_REQUESTER","Only the person who sent this request can withdraw it.");if(!"PENDING".equals(r.get(0)[1]))throw new ApiError(409,"ALREADY_DECIDED","Only pending requests can be withdrawn.");db.update("UPDATE join_requests SET status='WITHDRAWN',decided_at=CURRENT_TIMESTAMP WHERE id=?",requestId);return Map.of("status","WITHDRAWN");}

    @PostMapping("/requests/{requestId}/revive")
    @Transactional
    Map<String,String> revive(@RequestHeader("Authorization") String auth,@PathVariable long requestId){long owner=tokens.userId(auth);var r=db.query("SELECT r.status,p.author_id,p.status,p.deadline FROM join_requests r JOIN content_posts p ON p.id=r.post_id WHERE r.id=?",(x,n)->new Object[]{x.getString(1),x.getLong(2),x.getString(3),x.getDate(4)},requestId);if(r.isEmpty())throw new ApiError(404,"REQUEST_NOT_FOUND","Request not found.");if(((Number)r.get(0)[1]).longValue()!=owner)throw new ApiError(403,"NOT_OWNER","Only the person who posted can revive a request.");if(!Set.of("REJECTED","EXPIRED").contains(r.get(0)[0]))throw new ApiError(409,"NOT_REVIVABLE","Only declined or expired requests can be revived.");if(!"OPEN".equals(r.get(0)[2])||r.get(0)[3]!=null&&((java.sql.Date)r.get(0)[3]).toLocalDate().isBefore(LocalDate.now()))throw new ApiError(409,"POST_NOT_OPEN","Reopen the post before reviving this request.");db.update("UPDATE join_requests SET status='PENDING',decided_at=NULL,response_note=NULL WHERE id=?",requestId);db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT requester_id,?,post_id,'REQUEST_REVIVED','The person who posted has reopened your request.' FROM join_requests WHERE id=?",owner,requestId);return Map.of("status","PENDING");}

    @PostMapping("/{postId}/close")
    @Transactional
    Map<String,String> close(@RequestHeader("Authorization") String auth,@PathVariable long postId){long user=tokens.userId(auth);var rows=db.query("SELECT author_id,status FROM content_posts WHERE id=?",(r,n)->new Object[]{r.getLong(1),r.getString(2)},postId);if(rows.isEmpty())throw new ApiError(404,"POST_NOT_FOUND","Post not found.");if(((Number)rows.get(0)[0]).longValue()!=user)throw new ApiError(403,"NOT_OWNER","Only the person who posted can close it.");if(!"OPEN".equals(rows.get(0)[1]))throw new ApiError(409,"NOT_OPEN","This post is already closed.");db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT requester_id,?,post_id,'POST_CLOSED','The person who posted closed this opportunity.' FROM join_requests WHERE post_id=? AND status='PENDING'",user,postId);db.update("UPDATE content_posts SET status='CLOSED' WHERE id=?",postId);db.update("UPDATE join_requests SET status='EXPIRED',decided_at=CURRENT_TIMESTAMP,sys_note='The post was closed.' WHERE post_id=? AND status='PENDING'",postId);return Map.of("status","CLOSED");}

    @PostMapping("/{postId}/reopen")
    Map<String,String> reopen(@RequestHeader("Authorization") String auth,@PathVariable long postId){long user=tokens.userId(auth);var r=db.query("SELECT author_id,status,deadline FROM content_posts WHERE id=?",(x,n)->new Object[]{x.getLong(1),x.getString(2),x.getDate(3)},postId);if(r.isEmpty())throw new ApiError(404,"POST_NOT_FOUND","Post not found.");if(((Number)r.get(0)[0]).longValue()!=user)throw new ApiError(403,"NOT_OWNER","Only the person who posted can reopen it.");if(!Set.of("CLOSED","EXPIRED").contains(r.get(0)[1]))throw new ApiError(409,"NOT_REOPENABLE","Only a closed or expired post can be reopened.");db.update("UPDATE content_posts SET status='OPEN',deadline=CASE WHEN deadline IS NOT NULL AND deadline<CURRENT_DATE THEN DATE_ADD(CURRENT_DATE,INTERVAL 3 DAY) ELSE deadline END WHERE id=?",postId);return Map.of("status","OPEN");}
}
