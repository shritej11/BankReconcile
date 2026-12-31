package com.bankreconcile.controller;

import com.bankreconcile.security.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class RecoveryController {
    private final RecoveryService service;
    private final AttemptLimits limits;

    public RecoveryController(RecoveryService service, AttemptLimits limits) {
        this.service=service;
        this.limits=limits;
    }

    public record Enroll(@Email @NotBlank @Size(max=254) String email,
                         @NotBlank @Size(max=72) String password) {}
    public record Forgot(@NotBlank @Size(max=100) String username) {}
    public record Verify(@NotBlank @Size(max=64) String token) {}
    public record Reset(@NotBlank @Size(max=64) String token,
                        @NotBlank @Size(max=72) String newPassword) {}

    @GetMapping("/recovery")
    public RecoveryService.Address address(@AuthenticationPrincipal AccountPrincipal user) {
        return service.address(user.getUserId());
    }

    @PostMapping("/recovery") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enroll(@AuthenticationPrincipal AccountPrincipal user, @Valid @RequestBody Enroll dto) {
        limits.check("enroll:"+user.getUserId(),5,900);
        service.enroll(user,dto.email(),dto.password());
    }

    @PostMapping("/forgot") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgot(@Valid @RequestBody Forgot dto, HttpServletRequest request) {
        limits.check("forgot-ip:"+request.getRemoteAddr(),20,900);
        limits.check("forgot:"+dto.username().trim(),3,900);
        service.forgot(dto.username().trim());
    }

    @PostMapping("/verify-email") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@Valid @RequestBody Verify dto) {
        service.verify(dto.token());
    }

    @PostMapping("/reset") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody Reset dto) {
        service.reset(dto.token(),dto.newPassword());
    }
}
