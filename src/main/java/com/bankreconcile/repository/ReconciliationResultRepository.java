package com.bankreconcile.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bankreconcile.enums.TransactionStatus;
import com.bankreconcile.model.ReconciliationResult;
import com.bankreconcile.projection.FinancialSummaryProjection;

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

    @Query(value = """
    WITH discrepancy_rows AS (
        SELECT r.id,
               ABS(COALESCE(
                   r.difference,
                   COALESCE(r.bank_amount, 0)
                   - COALESCE(r.gateway_amount, 0)
               )) AS amount
        FROM reconciliation_results r
        WHERE r.run_id = :runId
        AND r.status IN (
            'AMOUNT_MISMATCH',
            'MISSING_IN_BANK',
            'MISSING_IN_GATEWAY'
        )
    )
    SELECT
        COALESCE(SUM(r.amount), 0)
            AS "grossDiscrepancyAmount",

        COALESCE(SUM(
            CASE WHEN EXISTS (
                SELECT 1
                FROM disputes d
                WHERE d.reconciliation_result_id = r.id
                AND d.status = 'RESOLVED'
            )
            THEN r.amount
            ELSE 0
            END
        ), 0) AS "resolvedDiscrepancyAmount"

    FROM discrepancy_rows r
    """, nativeQuery = true)
    FinancialSummaryProjection getFinancialSummary(
            @Param("runId") Long runId);
}
