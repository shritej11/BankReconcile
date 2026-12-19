package com.bankreconcile.projection;

import java.math.BigDecimal;

import com.bankreconcile.enums.TransactionSource;

public interface TransactionSummaryProjection {

    TransactionSource getSource();

    Long getRecordCount();

    BigDecimal getTotalAmount();
}