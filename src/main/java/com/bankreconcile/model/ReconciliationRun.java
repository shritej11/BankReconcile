package com.bankreconcile.model;

import java.math.BigDecimal;
import java.time.Instant;

import com.bankreconcile.dto.ReconciliationResponseDTO;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "reconciliation_runs")
public class ReconciliationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_import_id", nullable = false)
    private ImportHistory bankImport;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gateway_import_id", nullable = false)
    private ImportHistory gatewayImport;

    private int totalReferences;
    private int matched;
    private int amountMismatch;
    private int missingInBank;
    private int missingInGateway;

    @Column(precision = 30, scale = 2)
    private BigDecimal totalBankAmount;

    @Column(precision = 30, scale = 2)
    private BigDecimal totalGatewayAmount;

    @Column(precision = 30, scale = 2)
    private BigDecimal netDifference;

    @Column(precision = 5, scale = 2)
    private BigDecimal matchRate;

    @Column(nullable = false)
    private Instant executedAt;

    public ReconciliationRun() {
    }

    public ReconciliationRun(
            ImportHistory bankImport,
            ImportHistory gatewayImport,
            ReconciliationResponseDTO dto,
            BigDecimal matchRate) {

        this.bankImport = bankImport;
        this.gatewayImport = gatewayImport;
        this.totalReferences = dto.totalReferences();
        this.matched = dto.matched();
        this.amountMismatch = dto.amountMismatch();
        this.missingInBank = dto.missingInBank();
        this.missingInGateway = dto.missingInGateway();
        this.totalBankAmount = dto.totalBankAmount();
        this.totalGatewayAmount = dto.totalGatewayAmount();
        this.netDifference = dto.netDifference();
        this.matchRate = matchRate;
        this.executedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public ImportHistory getBankImport() {
        return bankImport;
    }

    public ImportHistory getGatewayImport() {
        return gatewayImport;
    }

    public int getTotalReferences() {
        return totalReferences;
    }

    public int getMatched() {
        return matched;
    }

    public int getAmountMismatch() {
        return amountMismatch;
    }

    public int getMissingInBank() {
        return missingInBank;
    }

    public int getMissingInGateway() {
        return missingInGateway;
    }

    public BigDecimal getTotalBankAmount() {
        return totalBankAmount;
    }

    public BigDecimal getTotalGatewayAmount() {
        return totalGatewayAmount;
    }

    public BigDecimal getNetDifference() {
        return netDifference;
    }

    public BigDecimal getMatchRate() {
        return matchRate;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }
}