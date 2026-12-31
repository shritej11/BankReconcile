package com.bankreconcile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequestDTO(

    @NotBlank
    @Size(min = 3, max = 100)
    String username,

    @NotBlank
    @Size(min = 15, max = 72)
    String password

) {
}
