package com.bankreconcile.dto;

public record DashboardResponseDTO(

        TransactionAnalyticsDTO transactions,

        ReconciliationAnalyticsDTO reconciliation,

        DisputeAnalyticsDTO disputes,

        FinancialAnalyticsDTO financial,

        long totalImports,

        long totalReconciliationRuns

) {}