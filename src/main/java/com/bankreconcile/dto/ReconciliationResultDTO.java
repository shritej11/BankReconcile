package com.bankreconcile.dto;

import java.math.BigDecimal;

import com.bankreconcile.enums.TransactionStatus;

public record ReconciliationResultDTO(

        String referenceId,
        Long bankTransactionId,
        Long gatewayTransactionId,
        BigDecimal bankAmount,
        BigDecimal gatewayAmount,
        BigDecimal difference,
        TransactionStatus status

) {
}