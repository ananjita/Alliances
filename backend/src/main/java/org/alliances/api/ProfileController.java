package org.alliances.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/users")
public class ProfileController {
    private final JdbcTemplate db; private final TokenService tokens;
    public ProfileController(JdbcTemplate db,TokenService tokens){this.db=db;this.tokens=tokens;}
    public record ProfileEdit(@NotBlank @Size(max=100) String name,@NotBlank @Size(min=3,max=30) String username,
      @NotBlank @Size(max=160) String college,@NotBlank @Size(max=120) String department,@Size(max=40) String studentYear,@Size(max=100) String designation,
      @Size(max=500) String bio,@Size(max=40) String pronouns,@Size(max=500) String avatarUrl,@Size(max=300) String githubUrl,
      @Size(max=300) String linkedinUrl,@Size(max=300) String leetcodeUrl,@Size(max=300) String otherLink,List<String> skills,Boolean mentorAvailable){}

    @GetMapping("/me")
    Map<String,Object> me(@RequestHeader("Authorization") String auth){long id=tokens.userId(auth);return profile(id);}
    @PatchMapping("/me")
    @Transactional
    Map<String,Object> update(@RequestHeader("Authorization") String auth,@Valid @RequestBody ProfileEdit p){
        long id=tokens.userId(auth);String role=db.queryForObject("SELECT role FROM users WHERE id=?",String.class,id);
        if(role.equals("STUDENT")&&blank(p.studentYear())||role.equals("TEACHER")&&blank(p.designation()))throw new ApiError(400,"ROLE_DETAILS_REQUIRED","Year or designation is required for your role.");
        Integer count=db.queryForObject("SELECT COUNT(*) FROM users WHERE username=? AND id<>?",Integer.class,p.username().trim().toLowerCase(),id);
        if(count>0)throw new ApiError(409,"USERNAME_TAKEN","That username is already in use.");
        if(!validUrl(p.avatarUrl())||!validUrl(p.githubUrl())||!validUrl(p.linkedinUrl())||!validUrl(p.leetcodeUrl())||!validUrl(p.otherLink()))throw new ApiError(400,"INVALID_URL","Profile links must begin with http:// or https://.");
        db.update("UPDATE users SET name=?,username=?,college=?,department=?,student_year=?,designation=?,bio=COALESCE(?,bio),pronouns=COALESCE(?,pronouns),avatar_url=COALESCE(?,avatar_url),github_url=COALESCE(?,github_url),linkedin_url=COALESCE(?,linkedin_url),leetcode_url=COALESCE(?,leetcode_url),other_link=COALESCE(?,other_link),mentor_available=COALESCE(?,mentor_available) WHERE id=?",
          p.name().trim(),p.username().trim().toLowerCase(),p.college().trim(),p.department().trim(),role.equals("STUDENT")?p.studentYear():null,role.equals("TEACHER")?p.designation():null,p.bio(),p.pronouns(),p.avatarUrl(),p.githubUrl(),p.linkedinUrl(),p.leetcodeUrl(),p.otherLink(),p.mentorAvailable(),id);
        if(p.skills()!=null){if(p.skills().size()>30||p.skills().stream().filter(Objects::nonNull).anyMatch(s->s.length()>60))throw new ApiError(400,"INVALID_SKILLS","Use up to 30 skills, each no longer than 60 characters.");db.update("DELETE FROM user_skills WHERE user_id=?",id);for(String skill:new LinkedHashSet<>(p.skills()))if(skill!=null&&!skill.isBlank())db.update("INSERT INTO user_skills(user_id,skill) VALUES(?,?)",id,skill.trim());}
        return profile(id);
    }
    @GetMapping("/mentors")
    List<Map<String,Object>> mentors(@RequestHeader("Authorization") String auth){long user=tokens.userId(auth);return db.queryForList("SELECT id,name,username,role,college,department,student_year,designation,bio FROM users WHERE account_status='ACTIVE' AND mentor_available=TRUE AND id<>? ORDER BY role,name",user);}
    private Map<String,Object> profile(long id){var rows=db.query("SELECT id,email,role,name,username,college,department,student_year,designation,bio,pronouns,avatar_url,github_url,linkedin_url,leetcode_url,other_link,mentor_available,verification_status FROM users WHERE id=? AND account_status='ACTIVE'",(r,n)->{Map<String,Object> m=new LinkedHashMap<>();for(String c:List.of("id","email","role","name","username","college","department","student_year","designation","bio","pronouns","avatar_url","github_url","linkedin_url","leetcode_url","other_link","mentor_available","verification_status"))m.put(c,r.getObject(c));return m;},id);if(rows.isEmpty())throw new ApiError(404,"USER_NOT_FOUND","Account not found.");Map<String,Object> profile=rows.get(0);profile.put("skills",db.query("SELECT skill FROM user_skills WHERE user_id=? ORDER BY skill",(r,n)->r.getString(1),id));return profile;}
    private boolean blank(String s){return s==null||s.isBlank();}
    private boolean validUrl(String s){return s==null||s.isBlank()||s.matches("(?i)^https?://[^\\s]+$");}
}
