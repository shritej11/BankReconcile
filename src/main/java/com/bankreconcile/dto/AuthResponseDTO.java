package com.bankreconcile.dto;

import com.bankreconcile.enums.Role;

public record AuthResponseDTO(

    String token,
    String tokenType,
    String username,
    Role role,
    java.util.UUID sessionId,
    @com.fasterxml.jackson.annotation.JsonIgnore String refreshToken

) {
    @Override public String toString() {
        return "AuthResponseDTO[credentials redacted]";
    }
}
