package com.bankreconcile.security;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.*;
import org.springframework.web.server.ResponseStatusException;
import com.bankreconcile.dto.AuthResponseDTO;
import com.bankreconcile.repository.UserRepository;

@Service
public class SessionStore {
    private final JdbcTemplate db;
    private final JwtService jwt;
    private final UserRepository users;
    private static final SecureRandom RNG = new SecureRandom();

    public SessionStore(JdbcTemplate db, JwtService jwt, UserRepository users) {
        this.db=db;
        this.jwt=jwt;
        this.users=users;
    }

    static String secret() {
        byte[] bytes = new byte[32];
        RNG.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    @Transactional
    public AuthResponseDTO open(AccountPrincipal user) {
        String agent = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? attrs.getRequest().getHeader("User-Agent") : null;
        String device = agent == null ? "API client" : agent.substring(0, Math.min(160, agent.length()));
        UUID id = UUID.randomUUID();
        String token = secret();
        db.update("""
            INSERT INTO login_sessions(id,user_id,account_version,refresh_hash,device,expires)
            VALUES (?,?,?,?,?,now()+interval '7 days')
            """, id,user.getUserId(),user.getVersion(),digest(token),device);
        return issue(user,id,token);
    }

    private AuthResponseDTO issue(AccountPrincipal user, UUID id, String token) {
        return new AuthResponseDTO(jwt.generateToken(user,id),"Bearer",user.getUsername(),user.getRole(),id,token);
    }

    public boolean active(UUID id, AccountPrincipal user) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM login_sessions
             WHERE id=? AND user_id=? AND account_version=? AND expires>now())
            """, Boolean.class,id,user.getUserId(),user.getVersion()));
    }

    private record Stored(long userId, long version, String hash) {}

    // Commit a replay revocation even though the client receives a 401.
    @Transactional(noRollbackFor=ResponseStatusException.class)
    public AuthResponseDTO refresh(UUID id, String token) {
        var session = db.query("""
            SELECT user_id,account_version,refresh_hash FROM login_sessions
            WHERE id=? AND expires>now() FOR UPDATE
            """,(rs,n)->new Stored(rs.getLong(1),rs.getLong(2),rs.getString(3)),id)
                .stream().findFirst().orElseThrow(SessionStore::expired);
        String hash = digest(token);
        if (!session.hash.equals(hash)) {
            db.update("""
                DELETE FROM login_sessions WHERE id=? AND EXISTS
                (SELECT 1 FROM spent_refresh WHERE session_id=? AND digest=?)
                """,id,id,hash);
            throw expired();
        }
        var user=users.findById(session.userId).orElseThrow(SessionStore::expired);
        if (!user.isActive() || user.getVersion()!=session.version) throw expired();
        String next=secret();
        db.update("INSERT INTO spent_refresh(session_id,digest) VALUES (?,?)",id,hash);
        db.update("UPDATE login_sessions SET refresh_hash=?, renewed=now() WHERE id=?",digest(next),id);
        return issue(new AccountPrincipal(user),id,next);
    }

    private static ResponseStatusException expired() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sign in again.");
    }

    public record Device(UUID id, String device, Instant started, Instant renewed, Instant expires, boolean current) {}

    public List<Device> list(AccountPrincipal user, UUID current) {
        return db.query("""
            SELECT id,device,started,renewed,expires FROM login_sessions
            WHERE user_id=? AND account_version=? AND expires>now() ORDER BY renewed DESC
            """,(rs,n)->new Device(rs.getObject(1,UUID.class),rs.getString(2),
                    rs.getTimestamp(3).toInstant(),rs.getTimestamp(4).toInstant(),
                    rs.getTimestamp(5).toInstant(),current.equals(rs.getObject(1))),user.getUserId(),user.getVersion());
    }

    public void revoke(AccountPrincipal user, UUID id) {
        db.update("DELETE FROM login_sessions WHERE user_id=? AND id=?",user.getUserId(),id);
    }
}
