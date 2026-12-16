package com.bankreconcile.repository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.model.Transaction;


public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {

    List<Transaction> findBySource(
            TransactionSource source);

    List<Transaction> findByStatus(
            TransactionStatus status);

    List<Transaction> findByAmountGreaterThanEqual(
            BigDecimal amount);

    boolean existsByreferenceIdAndSource(
                String referenceId,
                TransactionSource source);

    List<Transaction> findBySourceAndReferenceIdIn(
            TransactionSource source,
            Set<String> referenceIds
            );

    List<Transaction> findByImportHistory_Id(Long importId);
}
