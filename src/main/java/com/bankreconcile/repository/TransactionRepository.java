package com.bankreconcile.repository;
import java.math.BigDecimal;
import java.util.List;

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
}
