package com.bankreconcile.dto;

import java.math.BigDecimal;
import java.util.List;

public record ReconciliationResponseDTO(

        Long runId,

        Long bankImportId,
        Long gatewayImportId,

        int totalReferences,
        int matched,
        int amountMismatch,
        int missingInBank,
        int missingInGateway,

        BigDecimal totalBankAmount,
        BigDecimal totalGatewayAmount,
        BigDecimal netDifference,

        BigDecimal matchRate,

        List<ReconciliationResultDTO> results

) {
}