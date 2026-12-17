package com.bankreconcile.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.model.ReconciliationResult;

public interface ReconciliationResultRepository
        extends JpaRepository<ReconciliationResult, Long> {

    Page<ReconciliationResult>
        findByReconciliationRun_Id(
            Long runId,
            Pageable pageable);

    Page<ReconciliationResult>
        findByReconciliationRun_IdAndStatus(
            Long runId,
            TransactionStatus status,
            Pageable pageable);
}