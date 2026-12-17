package com.bankreconcile.dto;

import jakarta.validation.constraints.*;

import com.bankreconcile.enums.Role;

public record CreateUserRequestDTO(

    @NotBlank
    @Size(min = 3, max = 100)
    String username,

    @NotBlank
    @Size(min = 8, max = 72)
    String password,

    @NotNull
    Role role

) {
}