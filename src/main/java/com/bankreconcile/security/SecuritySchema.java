package com.bankreconcile.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SecuritySchema implements ApplicationRunner {
    private final JdbcTemplate db;
    public SecuritySchema(JdbcTemplate db) { this.db = db; }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        db.execute("""
            CREATE TABLE IF NOT EXISTS login_sessions (
                id uuid PRIMARY KEY, user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                account_version bigint NOT NULL, refresh_hash text NOT NULL,
                started timestamptz NOT NULL DEFAULT now(), renewed timestamptz NOT NULL DEFAULT now(),
                expires timestamptz NOT NULL, device varchar(160) NOT NULL)
            """);
        db.execute("CREATE INDEX IF NOT EXISTS sessions_by_user ON login_sessions(user_id, expires)");
        db.execute("""
            CREATE TABLE IF NOT EXISTS spent_refresh (
                session_id uuid NOT NULL REFERENCES login_sessions(id) ON DELETE CASCADE,
                digest text NOT NULL, PRIMARY KEY(session_id, digest))
            """);
        db.execute("""
            CREATE TABLE IF NOT EXISTS login_limits (
                bucket text PRIMARY KEY, attempts int NOT NULL, expires timestamptz NOT NULL)
            """);
        db.execute("""
            CREATE TABLE IF NOT EXISTS recovery_addresses (
                user_id bigint PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE, email text NOT NULL)
            """);
        db.execute("""
            CREATE TABLE IF NOT EXISTS recovery_links (
                user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE, purpose text NOT NULL,
                email text NOT NULL, account_version bigint NOT NULL, digest text UNIQUE NOT NULL,
                expires timestamptz NOT NULL, PRIMARY KEY(user_id, purpose))
            """);
        db.execute("CREATE INDEX IF NOT EXISTS txn_import_page ON transactions(import_id, id)");
        db.execute("CREATE INDEX IF NOT EXISTS txn_status_page ON transactions(status, id)");
        db.execute("CREATE INDEX IF NOT EXISTS txn_amount_page ON transactions(amount, id)");
    }

    @Scheduled(initialDelay=3600000, fixedDelay=3600000)
    public void cleanup() {
        db.update("""
            DELETE FROM login_sessions s USING users u
             WHERE s.user_id=u.id AND (s.expires<=now() OR s.account_version<>u.version OR NOT u.active)
            """);
        db.update("DELETE FROM login_limits WHERE expires <= now()");
        db.update("DELETE FROM recovery_links WHERE expires <= now()");
    }
}
