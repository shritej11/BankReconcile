package com.bankreconcile.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.*;
import org.springframework.transaction.annotation.Transactional;

import com.bankreconcile.model.ReconciliationBatch;
import com.bankreconcile.model.ReconciliationBatch.Status;

import jakarta.persistence.LockModeType;

public interface ReconciliationBatchRepository extends JpaRepository<ReconciliationBatch, Long> {

    // Atomic across callers. A repeated submission only requeues a failed pair.
    @Modifying
    @Query(value = """
            INSERT INTO reconciliation_batches (bank_import_id, gateway_import_id, status, queued_at)
            VALUES (?1, ?2, 'QUEUED', CURRENT_TIMESTAMP)
            ON CONFLICT (bank_import_id, gateway_import_id) DO UPDATE
            SET status = 'QUEUED', queued_at = CURRENT_TIMESTAMP
            WHERE reconciliation_batches.status = 'FAILED'
            """, nativeQuery = true)
    void enqueue(Long bankId, Long gatewayId);

    ReconciliationBatch findByBankImportIdAndGatewayImportId(Long bankId, Long gatewayId);

    List<ReconciliationBatch> findTop10ByStatusOrderByQueuedAtAscIdAsc(Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ReconciliationBatch> findLockedById(Long id);

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE reconciliation_batches SET status = 'FAILED'
            WHERE id = ?1 AND status = 'QUEUED'
            """, nativeQuery = true)
    void markFailed(Long id);
}
