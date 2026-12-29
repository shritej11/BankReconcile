package com.bankreconcile;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import com.bankreconcile.dto.*;
import com.bankreconcile.enums.Role;

class SecurityApiTests extends PostgresTestSupport {
    @Autowired MockMvc mvc;
    private static final String PASSWORD = "passwordForTests";
    private static final String DASHBOARD = "/api/analytics/dashboard?runId=9999";
    private static final String USER = """
            {"username":"reader","password":"passwordForTests"}
            """;

    private String bearer(String username) {
        return "Bearer " + auth.login(new LoginRequestDTO(username, PASSWORD)).token();
    }

    @Test void adminsManageAccessAndInvalidatePriorSessions() throws Exception {
        String admin = bearer("testadmin");
        var user = auth.register(new RegisterRequestDTO("reader", PASSWORD));
        String url = "/api/admin/users/" + user.id();
        String reader = bearer("reader");
        String promote = """
                {"role":"MANAGER","active":true,"version":0}
                """;
        mvc.perform(get("/api/admin/users").header(AUTHORIZATION, reader)).andExpect(status().isForbidden());
        mvc.perform(put(url).header(AUTHORIZATION, reader).contentType(APPLICATION_JSON).content(promote))
                .andExpect(status().isForbidden());
        mvc.perform(put(url).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(promote))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.version").value(1)).andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(put(url).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content(promote))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/transactions").header(AUTHORIZATION, reader)).andExpect(status().isUnauthorized());
        String manager = bearer("reader");
        mvc.perform(get("/api/audit-logs?action=UPDATE_USER&status=SUCCESS").header(AUTHORIZATION, manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(put(url).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content("""
                {"role":"MANAGER","active":false,"version":1}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(USER))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(url).header(AUTHORIZATION, admin).contentType(APPLICATION_JSON).content("""
                {"role":"MANAGER","active":true,"version":2}
                """)).andExpect(status().isOk());
        mvc.perform(get("/api/transactions").header(AUTHORIZATION, manager)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/transactions").header(AUTHORIZATION, bearer("reader"))).andExpect(status().isOk());
    }

    @Test void adminCannotRemoveOwnAccess() throws Exception {
        Long id = auth.getAllUsers().getFirst().id();
        mvc.perform(put("/api/admin/users/" + id).header(AUTHORIZATION, bearer("testadmin"))
                .contentType(APPLICATION_JSON).content("""
                {"role":"ANALYST","active":false,"version":0}
                """)).andExpect(status().isConflict());
    }

    @Test void changingPasswordRequiresCurrentPasswordAndRevokesToken() throws Exception {
        auth.register(new RegisterRequestDTO("reader", PASSWORD));
        String token = bearer("reader");
        String path = "/api/auth/password";
        mvc.perform(put(path).header(AUTHORIZATION, token).contentType(APPLICATION_JSON).content("""
                {"currentPassword":"badpassword","newPassword":"updatedPassword"}
                """)).andExpect(status().isBadRequest());
        mvc.perform(put(path).header(AUTHORIZATION, token).contentType(APPLICATION_JSON).content("""
                {"currentPassword":"passwordForTests","newPassword":"updatedPassword"}
                """)).andExpect(status().isNoContent());
        mvc.perform(get("/api/transactions").header(AUTHORIZATION, token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(USER))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content(USER.replace(PASSWORD, "updatedPassword"))).andExpect(status().isOk());
    }

    @Test void publicRegistrationCreatesAnalystAndRejectsDuplicate() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content(USER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ANALYST"))
                .andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content(USER))
                .andExpect(status().isConflict());
    }

    @Test void successfulLoginIssuesBearerToken() throws Exception {
        auth.register(new RegisterRequestDTO("reader", PASSWORD));
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test void failedLoginIsAuditedWithoutCredentials() throws Exception {
        String admin = bearer("testadmin");
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(USER))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/audit-logs?action=LOGIN&status=FAILED").header(AUTHORIZATION, admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].actor").value("ANONYMOUS"))
                .andExpect(jsonPath("$.content[0].failureType").value("BadCredentialsException"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(PASSWORD))));
    }

    @Test void missingTokenIsRejectedBeforeRunLookup() throws Exception {
        mvc.perform(get(DASHBOARD)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test void malformedTokenCannotAuthenticate() throws Exception {
        mvc.perform(get(DASHBOARD).header(AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test void authenticatedMissingRunRemains404() throws Exception {
        mvc.perform(get(DASHBOARD).header(AUTHORIZATION, bearer("testadmin")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Reconciliation run not found: 9999"));
    }

    @Test void analystCannotReadAuditHistoryOrDelete() throws Exception {
        auth.register(new RegisterRequestDTO("analyst", PASSWORD));
        String analyst = bearer("analyst");
        mvc.perform(get("/api/audit-logs").header(AUTHORIZATION, analyst)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/transactions/1").header(AUTHORIZATION, analyst)).andExpect(status().isForbidden());
    }

    @Test void managerCanReviewHistoryButCannotSubmitBatches() throws Exception {
        auth.createUserByAdmin(new CreateUserRequestDTO("manager", PASSWORD, Role.MANAGER));
        String manager = bearer("manager");
        mvc.perform(get("/api/audit-logs?username=manager&size=1").header(AUTHORIZATION, manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].username").value("manager"));
        mvc.perform(post("/api/reconciliation/batches").header(AUTHORIZATION, manager)
                .contentType(APPLICATION_JSON).content("""
                        {"bankImportId":1,"gatewayImportId":2}
                        """)).andExpect(status().isForbidden());
    }

    @Test void invalidTransactionNeverReachesPersistence() throws Exception {
        String admin = bearer("testadmin");
        mvc.perform(post("/api/transactions").header(AUTHORIZATION, admin)
                .contentType(APPLICATION_JSON).content("""
                        {"referenceId":"A","amount":-1,"source":"BANK"}
                        """)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.amount").exists());
        mvc.perform(get("/api/transactions").header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }
}
