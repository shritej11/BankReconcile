package com.bankreconcile.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record  ReconciliationRequestDTO(
    @NotNull(message = "Bank import ID is required")
    @Positive(message = "Bank import ID must be positive")
    Long bankImportId,

    @NotNull(message = "Gateway import ID is required")
    @Positive(message = "Gateway import ID must be positive")
    Long gatewayImportId
){

}
