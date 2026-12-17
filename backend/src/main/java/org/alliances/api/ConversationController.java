package org.alliances.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/chats")
public class ConversationController {
    private final JdbcTemplate db;private final TokenService tokens;
    public ConversationController(JdbcTemplate db,TokenService tokens){this.db=db;this.tokens=tokens;}
    public record Message(@NotBlank @Size(max=3000) String body){}
    @GetMapping List<Map<String,Object>> chats(@RequestHeader("Authorization") String auth){long user=tokens.userId(auth);return db.queryForList("SELECT c.id,c.post_id,c.title,c.closed,c.created_at,(SELECT x.body FROM messages x WHERE x.conversation_id=c.id ORDER BY x.created_at DESC,x.id DESC LIMIT 1) last_message,(SELECT x.created_at FROM messages x WHERE x.conversation_id=c.id ORDER BY x.created_at DESC,x.id DESC LIMIT 1) last_message_at,(SELECT u.name FROM conversation_members cm JOIN users u ON u.id=cm.user_id WHERE cm.conversation_id=c.id AND cm.user_id<>? LIMIT 1) partner_name FROM conversations c JOIN conversation_members m ON m.conversation_id=c.id WHERE m.user_id=? ORDER BY c.created_at DESC",user,user);}
    @GetMapping("/{id}/messages") List<Map<String,Object>> messages(@RequestHeader("Authorization") String auth,@PathVariable long id){long user=tokens.userId(auth);member(id,user);return db.queryForList("SELECT m.id,m.sender_id,m.body,m.created_at,u.name sender_name FROM messages m LEFT JOIN users u ON u.id=m.sender_id WHERE m.conversation_id=? ORDER BY m.created_at",id);}
    @PostMapping("/{id}/messages") Map<String,Object> send(@RequestHeader("Authorization") String auth,@PathVariable long id,@Valid @RequestBody Message message){long user=tokens.userId(auth);member(id,user);Boolean closed=db.queryForObject("SELECT closed FROM conversations WHERE id=?",Boolean.class,id);if(Boolean.TRUE.equals(closed))throw new ApiError(409,"CHAT_CLOSED","This conversation is closed.");db.update("INSERT INTO messages(conversation_id,sender_id,body) VALUES(?,?,?)",id,user,message.body().trim());return Map.of("status","sent");}
    @PostMapping("/{id}/close") Map<String,String> close(@RequestHeader("Authorization") String auth,@PathVariable long id){long user=tokens.userId(auth);Long owner=db.query("SELECT owner_id FROM conversations WHERE id=?",r->r.next()?r.getLong(1):null,id);if(owner==null)throw new ApiError(404,"CHAT_NOT_FOUND","Conversation not found.");if(owner!=user)throw new ApiError(403,"NOT_OWNER","Only the post owner can close this conversation.");db.update("UPDATE conversations SET closed=TRUE WHERE id=?",id);return Map.of("status","closed");}
    private void member(long chat,long user){Integer n=db.queryForObject("SELECT COUNT(*) FROM conversation_members WHERE conversation_id=? AND user_id=?",Integer.class,chat,user);if(n==0)throw new ApiError(403,"NOT_MEMBER","This conversation is not available to your account.");}
}
