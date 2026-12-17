package org.alliances.api;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class TokenService {
    private final javax.crypto.SecretKey key;
    private final long hours;
    public TokenService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.hours:72}") long hours) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("Set JWT_SECRET to a random value of at least 32 characters.");
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); this.hours = hours;
    }
    public String issue(long id, String role) {
        Instant now=Instant.now();
        return Jwts.builder().subject(Long.toString(id)).claim("role",role).issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(hours*3600))).signWith(key).compact();
    }
    public long userId(String header) {
        if(header==null||!header.startsWith("Bearer ")) throw new ApiError(401,"AUTH_REQUIRED","Sign in to continue.");
        try { return Long.parseLong(Jwts.parser().verifyWith(key).build().parseSignedClaims(header.substring(7)).getPayload().getSubject()); }
        catch(Exception e) { throw new ApiError(401,"INVALID_TOKEN","Your session is invalid or expired."); }
    }
}
