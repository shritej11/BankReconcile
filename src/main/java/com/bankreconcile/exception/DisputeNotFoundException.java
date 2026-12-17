package com.bankreconcile.exception;

public class DisputeNotFoundException
        extends RuntimeException {

    public DisputeNotFoundException(String message) {
        super(message);
    }
}