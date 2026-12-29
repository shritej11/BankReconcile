package com.bankreconcile.dto;

import com.bankreconcile.enums.Role;

public record UserResponseDTO(

    Long id,
    String username,
    Role role,
    boolean active,
    long version

) {
}
