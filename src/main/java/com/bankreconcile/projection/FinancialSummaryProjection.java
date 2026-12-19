package com.bankreconcile.projection;

import java.math.BigDecimal;

public interface FinancialSummaryProjection {

    BigDecimal getGrossDiscrepancyAmount();

    BigDecimal getResolvedDiscrepancyAmount();
}