package com.bankreconcile.exception;

public class ImportNotFoundException extends RuntimeException {
    public ImportNotFoundException(String message) {
        super(message);
    }
    
}
