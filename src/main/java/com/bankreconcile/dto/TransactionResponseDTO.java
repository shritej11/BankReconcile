package com.bankreconcile.dto;

import java.math.BigDecimal;

import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;

public class TransactionResponseDTO {

    private Long id;
    private String referenceId;
    private BigDecimal amount;
    private TransactionSource source;
    private TransactionStatus status;

    public TransactionResponseDTO(
            Long id,
            String referenceId,
            BigDecimal amount,
            TransactionSource source,
            TransactionStatus status) {

        this.id = id;
        this.referenceId = referenceId;
        this.amount = amount;
        this.source = source;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public TransactionSource getSource() {
        return source;
    }

    public TransactionStatus getStatus() {
        return status;
    }
}
