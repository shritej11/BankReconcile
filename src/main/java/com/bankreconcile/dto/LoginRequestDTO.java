package com.bankreconcile.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequestDTO(

    @NotBlank
    @jakarta.validation.constraints.Size(max=100)
    String username,

    @NotBlank
    @jakarta.validation.constraints.Size(max=72)
    String password

) {
}
