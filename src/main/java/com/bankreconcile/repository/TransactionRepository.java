package com.bankreconcile.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.bankreconcile.enums.TransactionSource;
import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.model.Transaction;
import com.bankreconcile.projection.TransactionSummaryProjection;

public interface TransactionRepository
        extends JpaRepository<Transaction, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Transaction> {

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
    long countByImportHistory_Id(Long importId);

    @Query("""
    SELECT t.source AS source,
           COUNT(t) AS recordCount,
           SUM(t.amount) AS totalAmount
    FROM Transaction t
    GROUP BY t.source
    """)
    List<TransactionSummaryProjection> getTransactionSummary();
}
