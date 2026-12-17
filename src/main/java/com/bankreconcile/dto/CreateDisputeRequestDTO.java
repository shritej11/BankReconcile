package com.bankreconcile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateDisputeRequestDTO(

    @NotNull
    @Positive
    Long reconciliationResultId,

    @NotBlank
    @Size(max = 1000)
    String reason

) {
}