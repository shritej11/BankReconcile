package com.bankreconcile.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ReconciliationAnalyticsDTO(

        Long runId,
        int totalReferences,
        int matched,
        int amountMismatch,
        int missingInBank,
        int missingInGateway,
        int totalDiscrepancies,
        BigDecimal totalBankAmount,
        BigDecimal totalGatewayAmount,
        BigDecimal netDifference,
        BigDecimal matchRate,
        Instant executedAt

) {}