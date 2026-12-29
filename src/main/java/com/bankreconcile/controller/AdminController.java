package com.bankreconcile.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;

import com.bankreconcile.dto.*;
import com.bankreconcile.service.AuthService;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AuthService authService;

    public AdminController(AuthService authService) {

        this.authService = authService;
    }

    @PostMapping("/users")
    public ResponseEntity<UserResponseDTO> createUser(
            @Valid @RequestBody CreateUserRequestDTO dto) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.createUserByAdmin(dto));
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserResponseDTO>> getAllUsers() {

        return ResponseEntity.ok(authService.getAllUsers());
    }

    @PutMapping("/users/{id}")
    public UserResponseDTO updateUser(@PathVariable Long id,
            @Valid @RequestBody UpdateUserRequestDTO dto, java.security.Principal principal) {
        return authService.updateUser(id, dto, principal.getName());
    }
}
