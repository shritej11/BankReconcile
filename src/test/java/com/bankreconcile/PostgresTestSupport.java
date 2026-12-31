package com.bankreconcile;

import static com.bankreconcile.enums.TransactionSource.*;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.bankreconcile.dto.*;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "spring.docker.compose.enabled=false",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.show-sql=false",
    "spring.batch.jdbc.initialize-schema=always",
    "app.reconciliation.cron=-",
    "app.admin.username=testadmin",
    "app.admin.password=passwordForTests",
    "jwt.secret=YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXoxMjM0NTY=",
    "jwt.expiration=3600000"
})
abstract class PostgresTestSupport {

    // One disposable database per test JVM, shared by Spring's cached context.
    private static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        postgres.start();
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired FileUploadService files;
    @Autowired ReconciliationService reconciliation;
    @Autowired AuthService auth;

    @BeforeEach
    void resetFixtures() throws Exception {
        // Use only the container connection. Keep sequences increasing for Spring Batch job identities.
        try (var connection = postgres.createConnection("");
             var statement = connection.createStatement()) {
            statement.execute("""
                    TRUNCATE audit_logs, reconciliation_batches, disputes, reconciliation_results,
                             reconciliation_runs, transactions, import_history
                    """);
            statement.execute("DELETE FROM users WHERE username <> 'testadmin'");
            statement.execute("TRUNCATE login_limits, login_sessions, spent_refresh, recovery_links, recovery_addresses");
        }
    }

    Long upload(TransactionSource source, String rows) {
        var csv = new MockMultipartFile("file", "fixture.csv", "text/csv",
                ("referenceId,amount\n" + rows).getBytes(UTF_8));
        return files.uploadFile(csv, source).getImportId();
    }

    ReconciliationRequestDTO pair() {
        return new ReconciliationRequestDTO(
                upload(BANK, "same,10\ndiff,20\nbank,30"),
                upload(GATEWAY, "same,10.00\ndiff,15\ngateway,40"));
    }

    ReconciliationResponseDTO reconcile() {
        return reconciliation.reconcile(pair());
    }

}
