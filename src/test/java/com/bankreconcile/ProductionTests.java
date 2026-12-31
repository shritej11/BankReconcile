package com.bankreconcile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.bankreconcile.dto.*;
import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.security.*;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;

class ProductionTests extends PostgresTestSupport {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    private static final String PASS = "passwordForTests";
    private static final String LOGIN = """
            {"username":"testadmin","password":"passwordForTests"}
            """;

    private AuthResponseDTO admin() {
        return auth.login(new LoginRequestDTO("testadmin", PASS));
    }

    @Test void refreshRotatesAndReplayRevokesOnlyThatSession() throws Exception {
        var first=admin();
        var other=admin();
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isOk()).andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(cookie().httpOnly("br_refresh",true)).andExpect(cookie().secure("br_refresh",true));
        Cookie old=new Cookie("br_refresh",first.refreshToken());
        mvc.perform(post("/api/auth/refresh").cookie(old)).andExpect(status().isBadRequest());
        var response=mvc.perform(post("/api/auth/refresh").cookie(old).header("X-Session-Id",first.sessionId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse();
        assertThat(response.getCookie("br_refresh").getValue()).isNotEqualTo(first.refreshToken());
        mvc.perform(post("/api/auth/refresh").cookie(old).header("X-Session-Id",first.sessionId()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/sessions").header(AUTHORIZATION,"Bearer "+first.token()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/sessions").header(AUTHORIZATION,"Bearer "+other.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test void revokeIsScopedAndLogoutInvalidatesAccess() throws Exception {
        auth.register(new RegisterRequestDTO("writer", PASS));
        var user=auth.login(new LoginRequestDTO("writer",PASS));
        var initial=admin();
        var second=admin();
        String route="/api/auth/sessions/"+initial.sessionId();
        mvc.perform(delete(route).header(AUTHORIZATION,"Bearer "+user.token())).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/sessions").header(AUTHORIZATION,"Bearer "+initial.token())).andExpect(status().isOk());
        mvc.perform(delete(route).header(AUTHORIZATION,"Bearer "+second.token())).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/sessions").header(AUTHORIZATION,"Bearer "+initial.token())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").header(AUTHORIZATION,"Bearer "+second.token())).andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/sessions").header(AUTHORIZATION,"Bearer "+second.token())).andExpect(status().isUnauthorized());
    }

    @Test void failedAttemptsExpireAndNewPasswordPolicyIsEnforced() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                .content(LOGIN.replace("testadmin","brandnew").replace(PASS,"passwordpassword")))
                .andExpect(status().isBadRequest());
        for(int i=0;i<5;i++) mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                .content(LOGIN.replace(PASS,"wrong"))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isTooManyRequests());
        db.update("update login_limits set expires=now()-interval '1 second'");
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(LOGIN)).andExpect(status().isOk());
    }

    @Test void boundedTransactionPageAndHealth() throws Exception {
        upload(TransactionSource.BANK,"RefA,5.00\nRefB,7.50\nRefC,3.20");
        String token="Bearer "+admin().token();
        mvc.perform(get("/api/transactions?page=0&size=1&minimum=5&source=BANK&sort=high&search=ref")
                .header(AUTHORIZATION,token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].referenceId").value("RefB"))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.unfilteredCount").value(3));
        mvc.perform(get("/api/transactions?page=0&size=101").header(AUTHORIZATION,token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP")).andExpect(jsonPath("$.components").doesNotExist());
    }
}
