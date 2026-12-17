package com.bankreconcile.dto;

import com.bankreconcile.enums.Role;

public record AuthResponseDTO(

    String token,
    String tokenType,
    String username,
    Role role

) {
}