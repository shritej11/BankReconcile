package com.bankreconcile.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.bankreconcile.enums.DisputeStatus;
import com.bankreconcile.model.Dispute;

public interface DisputeRepository
        extends JpaRepository<Dispute, Long> {

    boolean existsByReconciliationResult_Id(Long resultId);

    Page<Dispute> findByStatus(
            DisputeStatus status,
            Pageable pageable);

    long countByStatus(DisputeStatus status);
}