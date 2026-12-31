package com.bankreconcile.security;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AttemptLimits {
    private final JdbcTemplate db;
    public AttemptLimits(JdbcTemplate db) { this.db = db; }

    // PostgreSQL serializes concurrent updates to the same bucket across instances.
    public void check(String key, int limit, int seconds) {
        int attempts = db.queryForObject("""
            INSERT INTO login_limits AS l(bucket, attempts, expires)
            VALUES (?,1,now()+? * interval '1 second')
            ON CONFLICT(bucket) DO UPDATE SET
              attempts=CASE WHEN l.expires<=now() THEN 1 ELSE l.attempts+1 END,
              expires=CASE WHEN l.expires<=now() THEN excluded.expires ELSE l.expires END
            RETURNING attempts
            """,Integer.class,SessionStore.digest(key),seconds);
        if (attempts>limit) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                seconds==60 ? "Too many attempts. Try again in one minute."
                        : "Too many attempts. Try again in 15 minutes.");
    }
    public void clear(String key) {
        db.update("DELETE FROM login_limits WHERE bucket=?",SessionStore.digest(key));
    }
}
