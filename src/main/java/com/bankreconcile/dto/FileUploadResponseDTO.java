package com.bankreconcile.dto;

import java.math.BigDecimal;

import com.bankreconcile.enums.TransactionSource;

public class FileUploadResponseDTO {

    private Long importId;
    private String fileName;
    private long fileSize;
    private TransactionSource source;
    private int importedRecords;
    private String message;
    private BigDecimal totalAmount;
    private String fileHash;


    public FileUploadResponseDTO( Long importId, String fileName, long fileSize, TransactionSource source,int importedRecords, BigDecimal totalAmount, String fileHash, String message) {
        this.importId = importId;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.source = source;
        this.importedRecords = importedRecords;
        this.totalAmount = totalAmount;
        this.fileHash = fileHash;
        this.message = message;
        
    }

    public Long getImportId() {
        return importId;
    }

    public String getFileName() {
        return fileName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public TransactionSource getSource() {
        return source;
    }

    public int getImportedRecords() {
        return importedRecords;
    }   

    public String getFileHash() {
        return fileHash;
    }

    public String getMessage() {
        return message;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
    
}
