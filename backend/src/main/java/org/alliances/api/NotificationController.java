package org.alliances.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final JdbcTemplate db;private final TokenService tokens;
    public NotificationController(JdbcTemplate db,TokenService tokens){this.db=db;this.tokens=tokens;}
    @GetMapping List<Map<String,Object>> list(@RequestHeader("Authorization") String auth){long user=tokens.userId(auth);return db.queryForList("SELECT id,actor_id,post_id,event_type,message,read_at,created_at FROM notifications WHERE user_id=? ORDER BY created_at DESC LIMIT 100",user);}
    @PostMapping("/{id}/read") Map<String,String> read(@RequestHeader("Authorization") String auth,@PathVariable long id){long user=tokens.userId(auth);db.update("UPDATE notifications SET read_at=CURRENT_TIMESTAMP WHERE id=? AND user_id=?",id,user);return Map.of("status","read");}
    @PostMapping("/read-all") Map<String,String> readAll(@RequestHeader("Authorization") String auth){long user=tokens.userId(auth);db.update("UPDATE notifications SET read_at=CURRENT_TIMESTAMP WHERE user_id=? AND read_at IS NULL",user);return Map.of("status","read");}
}
