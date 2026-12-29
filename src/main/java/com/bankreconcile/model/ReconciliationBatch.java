package com.bankreconcile.model;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "reconciliation_batches", uniqueConstraints =
        @UniqueConstraint(columnNames = {"bank_import_id", "gateway_import_id"}))
public class ReconciliationBatch {
    public enum Status { QUEUED, COMPLETED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bank_import_id", nullable = false)
    private Long bankImportId;

    @Column(name = "gateway_import_id", nullable = false)
    private Long gatewayImportId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(nullable = false)
    private Instant queuedAt;

    private Long runId;

    public Long getId() { return id; }
    public Long getBankImportId() { return bankImportId; }
    public Long getGatewayImportId() { return gatewayImportId; }
    public Status getStatus() { return status; }
    public Instant getQueuedAt() { return queuedAt; }
    public Long getRunId() { return runId; }

    public void complete(Long runId) {
        this.runId = runId;
        status = Status.COMPLETED;
    }
}
