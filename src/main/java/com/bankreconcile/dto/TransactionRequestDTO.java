package com.bankreconcile.dto;

import java.math.BigDecimal;

import com.bankreconcile.enums.TransactionSource;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class TransactionRequestDTO {

    @NotBlank(message = "Reference ID is required")
    @Size(max = 100, message = "Reference ID is too long")
    private String referenceId;

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be greater than zero")
    @Digits(integer = 17, fraction = 2,
            message = "Invalid amount format")
    private BigDecimal amount;

    @NotNull(message = "Transaction source is required")
    private TransactionSource source;

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public TransactionSource getSource() {
        return source;
    }

    public void setSource(TransactionSource source) {
        this.source = source;
    }

}
