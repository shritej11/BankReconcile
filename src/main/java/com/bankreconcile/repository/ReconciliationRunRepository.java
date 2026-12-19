package com.bankreconcile.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bankreconcile.model.ReconciliationRun;

public interface ReconciliationRunRepository
        extends JpaRepository<ReconciliationRun, Long> 
        {

                Optional<ReconciliationRun> findFirstByOrderByExecutedAtDescIdDesc();
}