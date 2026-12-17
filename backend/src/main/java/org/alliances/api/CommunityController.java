package org.alliances.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
public class CommunityController {
    private final JdbcTemplate db; private final TokenService tokens;
    public CommunityController(JdbcTemplate db,TokenService tokens){this.db=db;this.tokens=tokens;}
    public record TextBody(@NotBlank @Size(max=3000) String body){}
    public record OfferBody(@NotBlank @Size(max=1500) String message){}
    public record SurveyBody(@NotBlank @Size(max=160) String title,@NotBlank @Size(max=1000) String prompt,List<String> choices){}
    public record SurveyAnswer(@NotBlank @Size(max=3000) String answer){}

    @GetMapping("/api/posts/{postId}/comments")
    List<Map<String,Object>> comments(@RequestHeader("Authorization") String auth,@PathVariable long postId){
        tokens.userId(auth);return db.queryForList("SELECT c.id,c.author_id,c.body,c.created_at,u.name,u.username,u.role FROM comments c JOIN users u ON u.id=c.author_id WHERE c.post_id=? ORDER BY c.created_at",postId);
    }
    @PostMapping("/api/posts/{postId}/comments")
    @Transactional
    Map<String,Object> comment(@RequestHeader("Authorization") String auth,@PathVariable long postId,@Valid @RequestBody TextBody b){
        long user=tokens.userId(auth);existsPost(postId);db.update("INSERT INTO comments(post_id,author_id,body) VALUES(?,?,?)",postId,user,b.body().trim());db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT author_id,?,?,'COMMENT',? FROM content_posts WHERE id=? AND author_id<>?",user,postId,"Someone commented on your post.",postId,user);return Map.of("status","created");
    }

    @PostMapping("/api/posts/{postId}/mentorship-offers")
    @Transactional
    Map<String,Object> offer(@RequestHeader("Authorization") String auth,@PathVariable long postId,@Valid @RequestBody OfferBody b){
        long user=tokens.userId(auth);if(!"MENTORSHIP_NEED".equals(postType(postId)))throw new ApiError(400,"NOT_MENTORSHIP_POST","This post is not asking for mentorship.");if(postAuthor(postId)==user)throw new ApiError(400,"OWN_POST","You cannot offer mentorship to yourself.");
        try{db.update("INSERT INTO mentorship_offers(post_id,mentor_id,message) VALUES(?,?,?)",postId,user,b.message().trim());}
        catch(org.springframework.dao.DuplicateKeyException e){throw new ApiError(409,"OFFER_EXISTS","You have already offered mentorship on this post.");}
        db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT author_id,?,?,'MENTORSHIP_OFFER',? FROM content_posts WHERE id=?",user,postId,"Someone offered to mentor you.",postId);
        return Map.of("status","OFFERED");
    }
    @GetMapping("/api/posts/{postId}/mentorship-offers")
    List<Map<String,Object>> offers(@RequestHeader("Authorization") String auth,@PathVariable long postId){
        long user=tokens.userId(auth);if(postAuthor(postId)!=user)throw new ApiError(403,"NOT_OWNER","Only the person who posted can view offers.");
        return db.queryForList("SELECT o.id,o.mentor_id,o.message,o.status,o.created_at,u.name,u.role,u.department FROM mentorship_offers o JOIN users u ON u.id=o.mentor_id WHERE o.post_id=? ORDER BY o.created_at",postId);
    }
    @PostMapping("/api/mentorship/offers/{offerId}/accept")
    @Transactional
    Map<String,String> acceptOffer(@RequestHeader("Authorization") String auth,@PathVariable long offerId){
        long user=tokens.userId(auth);var r=db.query("SELECT o.post_id,o.status,p.author_id,o.mentor_id FROM mentorship_offers o JOIN content_posts p ON p.id=o.post_id WHERE o.id=?",(x,n)->new Object[]{x.getLong(1),x.getString(2),x.getLong(3),x.getLong(4)},offerId);
        if(r.isEmpty())throw new ApiError(404,"OFFER_NOT_FOUND","Offer not found.");if(((Number)r.get(0)[2]).longValue()!=user)throw new ApiError(403,"NOT_OWNER","Only the person who asked can accept an offer.");
        if(!"OFFERED".equals(r.get(0)[1]))throw new ApiError(409,"ALREADY_DECIDED","This offer is no longer pending.");db.update("UPDATE mentorship_offers SET status='ACCEPTED' WHERE id=?",offerId);db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) VALUES(?,?,?,'MENTORSHIP_ACCEPTED',?)",r.get(0)[3],user,r.get(0)[0],"Your mentorship offer was accepted.");return Map.of("status","ACCEPTED");
    }

    @PostMapping("/api/surveys")
    @Transactional
    Map<String,Object> createSurvey(@RequestHeader("Authorization") String auth,@Valid @RequestBody SurveyBody b){
        if(b.choices()!=null&&(b.choices().size()>12||b.choices().stream().filter(Objects::nonNull).anyMatch(c->c.length()>250)))throw new ApiError(400,"INVALID_CHOICES","Use at most 12 answer choices, each up to 250 characters.");
        List<String> choices=b.choices()==null?List.of():b.choices().stream().filter(Objects::nonNull).map(String::trim).filter(c->!c.isBlank()).distinct().toList();
        long user=tokens.userId(auth);long id=SqlIds.insert(db,"INSERT INTO content_posts(author_id,post_type,title,body) VALUES(?,'SURVEY',?,?)",user,b.title().trim(),b.prompt().trim());db.update("INSERT INTO surveys(post_id) VALUES(?)",id);
        String questionType=choices.isEmpty()?"SHORT_TEXT":"SINGLE_CHOICE";
        db.update("INSERT INTO survey_questions(survey_id,prompt,question_type,position,required_answer) VALUES(?,?,?,1,TRUE)",id,b.prompt().trim(),questionType);
        Long qid=db.queryForObject("SELECT id FROM survey_questions WHERE survey_id=? AND position=1",Long.class,id);int pos=1;
        for(String c:choices)db.update("INSERT INTO survey_options(question_id,label,position) VALUES(?,?,?)",qid,c,pos++);
        return Map.of("id",id,"status","OPEN");
    }
    @GetMapping("/api/surveys/{surveyId}")
    Map<String,Object> survey(@RequestHeader("Authorization") String auth,@PathVariable long surveyId){
        tokens.userId(auth);var p=db.query("SELECT p.id,p.title,p.body,p.author_id,u.name FROM content_posts p JOIN users u ON u.id=p.author_id JOIN surveys s ON s.post_id=p.id WHERE p.id=?",(r,n)->Map.<String,Object>of("id",r.getLong("id"),"title",r.getString("title"),"prompt",r.getString("body"),"authorId",r.getLong("author_id"),"author",r.getString("name")),surveyId);
        if(p.isEmpty())throw new ApiError(404,"SURVEY_NOT_FOUND","Survey not found.");Map<String,Object> result=new HashMap<>(p.get(0));
        result.put("options",db.queryForList("SELECT o.id,o.label FROM survey_options o JOIN survey_questions q ON q.id=o.question_id WHERE q.survey_id=? ORDER BY o.position",surveyId));return result;
    }
    @PostMapping("/api/surveys/{surveyId}/responses")
    @Transactional
    Map<String,String> answer(@RequestHeader("Authorization") String auth,@PathVariable long surveyId,@Valid @RequestBody SurveyAnswer a){
        long user=tokens.userId(auth);var survey=db.query("SELECT q.id,p.author_id,p.status,(SELECT COUNT(*) FROM survey_options o WHERE o.question_id=q.id) FROM survey_questions q JOIN content_posts p ON p.id=q.survey_id WHERE q.survey_id=? ORDER BY q.position LIMIT 1",(r,n)->new Object[]{r.getLong(1),r.getLong(2),r.getString(3),r.getInt(4)},surveyId);
        if(survey.isEmpty())throw new ApiError(404,"SURVEY_NOT_FOUND","Survey not found.");Object[] item=survey.get(0);long q=((Number)item[0]).longValue();
        if(((Number)item[1]).longValue()==user)throw new ApiError(400,"OWN_SURVEY","You cannot respond to your own survey.");
        if(!"OPEN".equals(item[2]))throw new ApiError(409,"SURVEY_CLOSED","This survey is no longer accepting responses.");
        if(((Number)item[3]).intValue()>0&&db.queryForObject("SELECT COUNT(*) FROM survey_options WHERE question_id=? AND label=?",Integer.class,q,a.answer().trim())==0)throw new ApiError(400,"INVALID_ANSWER","Choose one of the survey's answer options.");
        long response;
        try{response=SqlIds.insert(db,"INSERT INTO survey_responses(survey_id,respondent_id) VALUES(?,?)",surveyId,user);}catch(org.springframework.dao.DuplicateKeyException e){throw new ApiError(409,"ALREADY_RESPONDED","You have already submitted a response to this survey.");}
        db.update("INSERT INTO survey_answers(response_id,question_id,answer_text) VALUES(?,?,?)",response,q,a.answer().trim());db.update("INSERT INTO notifications(user_id,actor_id,post_id,event_type,message) SELECT author_id,?,?,'SURVEY_RESPONSE',? FROM content_posts WHERE id=?",user,surveyId,"Someone responded to your survey.",surveyId);return Map.of("status","submitted");
    }
    @GetMapping("/api/surveys/{surveyId}/results")
    List<Map<String,Object>> results(@RequestHeader("Authorization") String auth,@PathVariable long surveyId){
        long user=tokens.userId(auth);if(postAuthor(surveyId)!=user)throw new ApiError(403,"NOT_OWNER","Only the survey creator can view responses.");
        return db.queryForList("SELECT r.id,r.respondent_id,r.submitted_at,a.answer_text FROM survey_responses r JOIN survey_answers a ON a.response_id=r.id WHERE r.survey_id=? ORDER BY r.submitted_at",surveyId);
    }

    @PostMapping("/api/posts/{postId}/reactions")
    Map<String,String> react(@RequestHeader("Authorization") String auth,@PathVariable long postId){long user=tokens.userId(auth);existsPost(postId);db.update("INSERT INTO post_reactions(post_id,user_id,reaction) VALUES(?,?,'LIKE') ON DUPLICATE KEY UPDATE reaction='LIKE'",postId,user);return Map.of("status","liked");}

    private void existsPost(long id){if(db.queryForObject("SELECT COUNT(*) FROM content_posts WHERE id=?",Integer.class,id)==0)throw new ApiError(404,"POST_NOT_FOUND","Post not found.");}
    private String postType(long id){var r=db.query("SELECT post_type FROM content_posts WHERE id=?",(x,n)->x.getString(1),id);if(r.isEmpty())throw new ApiError(404,"POST_NOT_FOUND","Post not found.");return r.get(0);}
    private long postAuthor(long id){var r=db.query("SELECT author_id FROM content_posts WHERE id=?",(x,n)->x.getLong(1),id);if(r.isEmpty())throw new ApiError(404,"POST_NOT_FOUND","Post not found.");return r.get(0);}
}
