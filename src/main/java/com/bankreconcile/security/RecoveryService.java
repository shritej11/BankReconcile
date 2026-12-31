package com.bankreconcile.security;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.bankreconcile.repository.UserRepository;

@Service
public class RecoveryService {
    private final JdbcTemplate db;
    private final RecoveryMail mail;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AttemptLimits limits;

    public RecoveryService(JdbcTemplate db, RecoveryMail mail, UserRepository users,
                           PasswordEncoder encoder, AttemptLimits limits) {
        this.db=db;
        this.mail=mail;
        this.users=users;
        this.encoder=encoder;
        this.limits=limits;
    }

    public record Address(boolean available, String email) {}

    public Address address(long id) {
        return new Address(mail.available(), db.queryForList(
                "SELECT email FROM recovery_addresses WHERE user_id=?",String.class,id)
                .stream().findFirst().orElse(null));
    }

    public void enroll(AccountPrincipal principal, String email, String password) {
        checkMail();
        var user=users.findById(principal.getUserId()).orElseThrow();
        if (user.getVersion()!=principal.getVersion() || !encoder.matches(password,user.getPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Current password is incorrect.");
        issue(user.getId(),user.getVersion(),email,"verify");
    }

    public void forgot(String username) {
        checkMail();
        db.query("""
            SELECT u.id,u.version,a.email FROM users u JOIN recovery_addresses a ON u.id=a.user_id
            WHERE u.active AND u.username=?
            """, rs -> {
                issue(rs.getLong(1),rs.getLong(2),rs.getString(3),"reset");
            },username);
    }

    private void checkMail() {
        if (!mail.available()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Email recovery is not configured on this server.");
    }

    private void issue(long userId, long version, String address, String purpose) {
        String token=SessionStore.secret();
        db.update("""
            INSERT INTO recovery_links(user_id,purpose,account_version,email,digest,expires)
            VALUES (?,?,?,?,?,now()+interval '15 minutes')
            ON CONFLICT(user_id,purpose) DO UPDATE SET account_version=excluded.account_version,
                email=excluded.email,digest=excluded.digest,expires=excluded.expires
            """,userId,purpose,version,address,SessionStore.digest(token));
        mail.send(address,purpose,token);
    }

    private record Link(long id, String username, String email) {}
    private Link consume(String purpose, String token) {
        var link=db.query("""
            SELECT u.id,u.username,l.email FROM recovery_links l
              JOIN users u ON u.id=l.user_id AND u.version=l.account_version
             WHERE l.purpose=? AND l.digest=? AND l.expires>now() AND u.active
             FOR UPDATE OF u
            """,(rs,n)->new Link(rs.getLong(1),rs.getString(2),rs.getString(3)),
                purpose,SessionStore.digest(token)).stream().findFirst().orElseThrow(this::invalid);
        if (db.update("DELETE FROM recovery_links WHERE user_id=? AND purpose=? AND digest=?",
                link.id,purpose,SessionStore.digest(token))!=1) throw invalid();
        return link;
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,"This link is invalid or expired. Request a new one.");
    }

    @Transactional
    public void verify(String token) {
        Link link=consume("verify",token);
        db.update("""
            INSERT INTO recovery_addresses(user_id,email) VALUES (?,?)
            ON CONFLICT (user_id) DO UPDATE SET email=excluded.email
            """,link.id,link.email);
        db.update("DELETE FROM recovery_links WHERE user_id=?",link.id);
    }

    @Transactional
    public void reset(String token, String password) {
        Link link=consume("reset",token);
        if (!link.email.equals(address(link.id).email())) throw invalid();
        var user=users.findById(link.id).orElseThrow();
        PasswordPolicy.check(password, user.getUsername());
        if (encoder.matches(password,user.getPassword()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a different password.");
        user.setPassword(encoder.encode(password));
        users.saveAndFlush(user);
        db.update("DELETE FROM recovery_links WHERE user_id=?",link.id);
        limits.clear("login:" + link.username);
    }
}
