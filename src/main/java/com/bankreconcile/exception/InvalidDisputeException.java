package com.bankreconcile.exception;

public class InvalidDisputeException
        extends RuntimeException {

    public InvalidDisputeException(String message) {
        super(message);
    }
}