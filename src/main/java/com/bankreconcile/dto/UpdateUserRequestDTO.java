package com.bankreconcile.dto;

import com.bankreconcile.enums.Role;
import jakarta.validation.constraints.*;

public record UpdateUserRequestDTO(
        @NotNull Role role,
        @NotNull Boolean active,
        @NotNull @PositiveOrZero Long version) {}
