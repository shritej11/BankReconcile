package com.bankreconcile.dto;

import com.bankreconcile.enums.DisputeStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResolveDisputeRequestDTO(

    @NotNull
    DisputeStatus status,

    @NotBlank
    @Size(max = 1000)
    String resolutionRemarks

) {
}