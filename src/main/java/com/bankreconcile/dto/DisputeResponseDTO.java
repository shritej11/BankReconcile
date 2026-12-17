package com.bankreconcile.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.bankreconcile.enums.DisputeStatus;
import com.bankreconcile.enums.TransactionStatus;

public record DisputeResponseDTO(

    Long id,
    Long reconciliationResultId,
    Long reconciliationRunId,

    String referenceId,
    BigDecimal bankAmount,
    BigDecimal gatewayAmount,
    BigDecimal difference,

    TransactionStatus reconciliationStatus,
    DisputeStatus disputeStatus,

    String reason,
    String raisedBy,
    String resolvedBy,
    String resolutionRemarks,

    Instant createdAt,
    Instant updatedAt,
    Instant resolvedAt

) {
}