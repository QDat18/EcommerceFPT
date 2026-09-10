package com.example.ecommerce.exception;

public class DataConstraintException extends RuntimeException {
    public DataConstraintException(String message) {
        super(message);
    }
}