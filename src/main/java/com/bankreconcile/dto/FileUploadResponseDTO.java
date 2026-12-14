package com.bankreconcile.dto;

import com.bankreconcile.enums.TransactionSource;

public class FileUploadResponseDTO {

    private String fileName;
    private long fileSize;
    private TransactionSource source;
    private int importedRecords;
    private String message;

    public FileUploadResponseDTO(String fileName, long fileSize, TransactionSource source,int importedRecords, String message) {
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.source = source;
        this.importedRecords = importedRecords;
        this.message = message;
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

    public String getMessage() {
        return message;
    }
    
}
