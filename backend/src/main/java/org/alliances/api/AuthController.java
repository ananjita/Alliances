package org.alliances.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final JdbcTemplate db;
    private final TokenService tokens;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    public AuthController(JdbcTemplate db, TokenService tokens) { this.db=db; this.tokens=tokens; }

    public record Register(@Email @NotBlank @Size(max=254) String email, @NotBlank @Size(min=8,max=100) String password,
        @NotBlank String role, @NotBlank @Size(max=100) String name, @NotBlank @Size(min=3,max=30) String username,
        @NotBlank @Size(max=160) String college, @NotBlank @Size(max=120) String department,
        @Size(max=40) String studentYear, @Size(max=100) String designation) {}
    public record Login(@Email @NotBlank String email, @NotBlank String password) {}

    @PostMapping("/register")
    @Transactional
    Map<String,Object> register(@Valid @RequestBody Register r) {
        String role=r.role().toUpperCase();
        if(!role.equals("STUDENT")&&!role.equals("TEACHER")) throw new ApiError(400,"INVALID_ROLE","Choose Student or Teacher.");
        if(role.equals("STUDENT")&&(blank(r.studentYear())||!blank(r.designation())) || role.equals("TEACHER")&&(blank(r.designation())||!blank(r.studentYear())))
            throw new ApiError(400,"ROLE_DETAILS_REQUIRED","Students need a year; teachers need a designation.");
        String email=r.email().trim().toLowerCase(), username=r.username().trim().toLowerCase();
        if(db.queryForObject("SELECT COUNT(*) FROM users WHERE email=? OR username=?",Integer.class,email,username)>0)
            throw new ApiError(409,"ACCOUNT_EXISTS","That email or username is already in use.");
        long id;
        try {
            id=SqlIds.insert(db,"INSERT INTO users(email,password_hash,role,name,username,college,department,student_year,designation) VALUES(?,?,?,?,?,?,?,?,?)",
              email,passwords.encode(r.password()),role,r.name().trim(),username,r.college().trim(),r.department().trim(),
              role.equals("STUDENT")?r.studentYear().trim():null,role.equals("TEACHER")?r.designation().trim():null);
        } catch (DuplicateKeyException e) {
            throw new ApiError(409,"ACCOUNT_EXISTS","That email or username is already in use.");
        }
        return Map.of("token",tokens.issue(id,role),"userId",id,"role",role);
    }

    @PostMapping("/login")
    Map<String,Object> login(@Valid @RequestBody Login r) {
        var rows=db.query("SELECT id,password_hash,role FROM users WHERE email=? AND account_status='ACTIVE'",
            (rs,n)->new Object[]{rs.getLong("id"),rs.getString("password_hash"),rs.getString("role")},r.email().trim().toLowerCase());
        if(rows.isEmpty()||!passwords.matches(r.password(),(String)rows.get(0)[1]))
            throw new ApiError(401,"LOGIN_FAILED","Email or password is incorrect.");
        long id=(Long)rows.get(0)[0]; String role=(String)rows.get(0)[2];
        return Map.of("token",tokens.issue(id,role),"userId",id,"role",role);
    }
    private boolean blank(String v) { return v==null||v.isBlank(); }
}
