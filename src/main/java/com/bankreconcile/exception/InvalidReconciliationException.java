package com.bankreconcile.exception;

public class InvalidReconciliationException extends RuntimeException{
    public InvalidReconciliationException(String message){
        super(message);
    }
}
