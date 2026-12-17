package com.bankreconcile.model;

import java.time.Instant;

import com.bankreconcile.enums.DisputeStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "disputes")
public class Dispute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "reconciliation_result_id",
        nullable = false,
        unique = true
    )
    private ReconciliationResult reconciliationResult;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DisputeStatus status;

    @Column(nullable = false)
    private String raisedBy;

    private String resolvedBy;

    @Column(length = 1000)
    private String resolutionRemarks;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant resolvedAt;

    @Version
    private Long version;

    public Dispute() {
    }

    public Dispute(
            ReconciliationResult reconciliationResult,
            String reason,
            String raisedBy) {

        this.reconciliationResult = reconciliationResult;
        this.reason = reason;
        this.raisedBy = raisedBy;
        this.status = DisputeStatus.OPEN;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public ReconciliationResult getReconciliationResult() {
        return reconciliationResult;
    }

    public String getReason() {
        return reason;
    }

    public DisputeStatus getStatus() {
        return status;
    }

    public String getRaisedBy() {
        return raisedBy;
    }

    public String getResolvedBy() {
        return resolvedBy;
    }

    public String getResolutionRemarks() {
        return resolutionRemarks;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setStatus(DisputeStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public void setResolvedBy(String resolvedBy) {
        this.resolvedBy = resolvedBy;
    }

    public void setResolutionRemarks(String resolutionRemarks) {
        this.resolutionRemarks = resolutionRemarks;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }
}