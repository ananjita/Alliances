package org.alliances.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PostExpiryScheduler {
    private final JdbcTemplate db;
    public PostExpiryScheduler(JdbcTemplate db){this.db=db;}

    @Scheduled(fixedDelay=60_000)
    @Transactional
    public void expireDuePosts(){
        db.update("INSERT INTO notifications(user_id,post_id,event_type,message) SELECT r.requester_id,r.post_id,'REQUEST_EXPIRED','The deadline passed before this request was reviewed.' FROM join_requests r JOIN content_posts p ON p.id=r.post_id WHERE r.status='PENDING' AND p.status='OPEN' AND p.deadline<CURRENT_DATE");
        db.update("UPDATE join_requests r JOIN content_posts p ON p.id=r.post_id SET r.status='EXPIRED',r.sys_note='The post deadline passed.',r.decided_at=CURRENT_TIMESTAMP WHERE r.status='PENDING' AND p.status='OPEN' AND p.deadline<CURRENT_DATE");
        db.update("INSERT INTO notifications(user_id,post_id,event_type,message) SELECT author_id,id,'POST_EXPIRED','Your post deadline has passed.' FROM content_posts WHERE status='OPEN' AND deadline<CURRENT_DATE");
        db.update("UPDATE content_posts SET status='EXPIRED' WHERE status='OPEN' AND deadline<CURRENT_DATE");
    }
}
