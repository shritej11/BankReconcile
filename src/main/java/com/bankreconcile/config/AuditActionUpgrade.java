package com.bankreconcile.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Hibernate schema update adds columns but does not expand existing enum checks. */
@Component
public class AuditActionUpgrade implements ApplicationRunner {
    private final JdbcTemplate jdbc;

    public AuditActionUpgrade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        jdbc.execute("""
            DO $upgrade$
            BEGIN
              IF EXISTS (
                SELECT 1 FROM pg_constraint
                WHERE conrelid = 'audit_logs'::regclass AND conname = 'audit_logs_action_check'
                  AND contype = 'c'
                  AND pg_get_constraintdef(oid) LIKE '%RESOLVE_DISPUTE%'
                  AND pg_get_constraintdef(oid) NOT LIKE '%EXPORT_REPORT%'
              ) THEN
                ALTER TABLE audit_logs DROP CONSTRAINT audit_logs_action_check,
                  ADD CONSTRAINT audit_logs_action_check CHECK (action IN (
                    'REGISTER','LOGIN','CREATE_USER','FILE_UPLOAD',
                    'CREATE_TRANSACTION','UPDATE_TRANSACTION','DELETE_TRANSACTION',
                    'RECONCILIATION_RUN','BATCH_SUBMISSION','BATCH_EXECUTION',
                    'CREATE_DISPUTE','INVESTIGATE_DISPUTE','RESOLVE_DISPUTE',
                    'UPDATE_USER','CHANGE_PASSWORD','EXPORT_REPORT'));
              END IF;
            END $upgrade$
            """);
    }
}
