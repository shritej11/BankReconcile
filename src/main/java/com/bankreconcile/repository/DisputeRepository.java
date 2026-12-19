package com.bankreconcile.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.bankreconcile.enums.DisputeStatus;
import com.bankreconcile.model.Dispute;
import com.bankreconcile.projection.DisputeSummaryProjection;

public interface DisputeRepository
        extends JpaRepository<Dispute, Long> {

    boolean existsByReconciliationResult_Id(Long resultId);

    Page<Dispute> findByStatus(
            DisputeStatus status,
            Pageable pageable);

    long countByStatus(DisputeStatus status);
    
    @Query("""
    SELECT d.status AS status,
           COUNT(d) AS recordCount
    FROM Dispute d
    GROUP BY d.status
    """)
List<DisputeSummaryProjection> getDisputeSummary();
}