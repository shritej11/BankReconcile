package com.bankreconcile.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.bankreconcile.enums.TransactionSource;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "import_history",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_import_hash_source",
            columnNames = {"file_hash", "source"}
        )
    }
)
public class ImportHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "file_name", nullable = false, length = 100)
    private String fileName;

    @Column(name = "file_hash", nullable = false, length = 64)
    private String fileHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionSource source;

    @Column(nullable = false)
    private int importedRecords;

    @Column(nullable = false, precision = 30, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private Instant importedAt;

    @OneToMany(
        mappedBy = "importHistory",
        fetch = FetchType.LAZY
    )
    private List<Transaction> transactions = new ArrayList<>();

    public ImportHistory() {
    }

    public ImportHistory(
            String fileName,
            String fileHash,
            TransactionSource source,
            int importedRecords,
            BigDecimal totalAmount) {

        this.fileName = fileName;
        this.fileHash = fileHash;
        this.source = source;
        this.importedRecords = importedRecords;
        this.totalAmount = totalAmount;
        this.importedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFileHash() {
        return fileHash;
    }

    public TransactionSource getSource() {
        return source;
    }

    public int getImportedRecords() {
        return importedRecords;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getImportedAt() {
        return importedAt;
    }

    public List<Transaction> getTransactions() {
        return transactions;
    }

    
}