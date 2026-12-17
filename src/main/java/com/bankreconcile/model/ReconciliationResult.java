package com.bankreconcile.model;

import java.math.BigDecimal;

import com.bankreconcile.dto.ReconciliationResultDTO;
import com.bankreconcile.enums.TransactionStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "reconciliation_results",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_run_reference",
            columnNames = {"run_id", "reference_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_result_run_status",
            columnList = "run_id, status"
        )
    }
)
public class ReconciliationResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private ReconciliationRun reconciliationRun;

    @Column(name = "reference_id", nullable = false, length = 100)
    private String referenceId;

    private Long bankTransactionId;

    private Long gatewayTransactionId;

    @Column(precision = 19, scale = 2)
    private BigDecimal bankAmount;

    @Column(precision = 19, scale = 2)
    private BigDecimal gatewayAmount;

    @Column(precision = 19, scale = 2)
    private BigDecimal difference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    public ReconciliationResult() {
    }

    public ReconciliationResult(
            ReconciliationRun run,
            ReconciliationResultDTO dto) {

        this.reconciliationRun = run;
        this.referenceId = dto.referenceId();
        this.bankTransactionId = dto.bankTransactionId();
        this.gatewayTransactionId = dto.gatewayTransactionId();
        this.bankAmount = dto.bankAmount();
        this.gatewayAmount = dto.gatewayAmount();
        this.difference = dto.difference();
        this.status = dto.status();
    }

    public Long getId() {
        return id;
    }

    public ReconciliationRun getReconciliationRun() {
        return reconciliationRun;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public Long getBankTransactionId() {
        return bankTransactionId;
    }

    public Long getGatewayTransactionId() {
        return gatewayTransactionId;
    }

    public BigDecimal getBankAmount() {
        return bankAmount;
    }

    public BigDecimal getGatewayAmount() {
        return gatewayAmount;
    }

    public BigDecimal getDifference() {
        return difference;
    }

    public TransactionStatus getStatus() {
        return status;
    }
}