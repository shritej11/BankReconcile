package com.bankreconcile.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.model.ImportHistory;

public interface ImportHistoryRepository
        extends JpaRepository<ImportHistory, Long> {

    boolean existsByFileHashAndSource(
            String fileHash,
            TransactionSource source);

    List<ImportHistory> findBySource(TransactionSource source);
}
