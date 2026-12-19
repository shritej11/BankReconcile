package com.bankreconcile.dto;

import java.math.BigDecimal;

public record TransactionAnalyticsDTO(

        long totalTransactions,

        long bankTransactions,

        long gatewayTransactions,

        BigDecimal totalBankAmount,

        BigDecimal totalGatewayAmount,

        BigDecimal netDifference

) {}