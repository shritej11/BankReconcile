package com.bankreconcile.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.bankreconcile.enums.TransactionSource;

public record ImportHistoryResponseDTO(
        Long id,
        String fileName,
        String fileHash,
        TransactionSource source,
        int importedRecords,
        BigDecimal totalAmount,
        Instant importedAt
) {
}