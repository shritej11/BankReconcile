package com.bankreconcile.dto;

import java.math.BigDecimal;

public record FinancialAnalyticsDTO(

        Long runId,
        BigDecimal netDifference,
        BigDecimal grossDiscrepancyAmount,
        BigDecimal resolvedDiscrepancyAmount,
        BigDecimal outstandingDiscrepancyAmount

) {}