package com.bankreconcile.dto;

import jakarta.validation.constraints.*;

public record ChangePasswordDTO(
        @NotBlank @Size(max = 72) String currentPassword,
        @NotBlank @Size(min = 15, max = 72) String newPassword) {}
