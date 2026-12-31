package com.bankreconcile.controller;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.bankreconcile.security.*;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import com.bankreconcile.dto.*;
import com.bankreconcile.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    private final SessionStore sessions;
    private final AttemptLimits limits;
    private final boolean secure;

    public AuthController(AuthService authService, SessionStore sessions, AttemptLimits limits,
                          @Value("${app.cookie-secure:true}") boolean secure) {
        this.authService = authService;
        this.sessions = sessions;
        this.limits = limits;
        this.secure = secure;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponseDTO> register(
            @Valid @RequestBody RegisterRequestDTO dto, HttpServletRequest request) {
        limits.check("register:" + request.getRemoteAddr(), 15, 900);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.register(dto));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO dto, HttpServletRequest request) {
        limits.check("ip:" + request.getRemoteAddr(), 40, 60);
        String key = "login:" + dto.username().trim();
        limits.check(key, 5, 900);
        var result = authService.login(dto);
        limits.clear(key);
        return signedIn(result);
    }

    private String cookie(String value) {
        return ResponseCookie.from("br_refresh", value).httpOnly(true).secure(secure)
                .sameSite("Strict").path("/api/auth/refresh")
                .maxAge(value.isEmpty() ? Duration.ZERO : Duration.ofDays(7)).build().toString();
    }

    private ResponseEntity<AuthResponseDTO> signedIn(AuthResponseDTO auth) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(auth.refreshToken())).body(auth);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponseDTO> refresh(@RequestHeader("X-Session-Id") UUID id,
            @CookieValue(name="br_refresh", defaultValue="") String token, HttpServletRequest request) {
        limits.check("refresh:" + request.getRemoteAddr(), 120, 60);
        return signedIn(sessions.refresh(id, token));
    }

    @GetMapping("/sessions")
    public List<SessionStore.Device> devices(@AuthenticationPrincipal AccountPrincipal user,
            @RequestAttribute UUID sessionId) {
        return sessions.list(user, sessionId);
    }

    @DeleteMapping("/sessions/{id}")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal AccountPrincipal user, @PathVariable UUID id) {
        sessions.revoke(user, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AccountPrincipal user,
            @RequestAttribute UUID sessionId) {
        sessions.revoke(user, sessionId);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("")).build();
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePasswordDTO dto,
            java.security.Principal principal) {
        limits.check("password:" + principal.getName(),5,900);
        authService.changePassword(principal.getName(), dto);
        limits.clear("password:" + principal.getName());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("")).build();
    }
}
