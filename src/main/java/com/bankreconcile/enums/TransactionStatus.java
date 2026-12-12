package com.bankreconcile.enums;

public enum  TransactionStatus {
    PENDING,
    MATCHED,
    AMOUNT_MISMATCH,
    MISSING_IN_BANK,
    MISSING_IN_GATEWAY,
    DUPLICATE
}
