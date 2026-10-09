package com.example.ecommerce.exception;

import lombok.Getter;
import java.util.Map;

@Getter
public class FieldValidationException extends RuntimeException {
    private final String code;
    private final Map<String, String> errors;
    public FieldValidationException(String code, String field, String message) {
        super(message);
        this.code = code;
        this.errors = Map.of(field, message);
    }
}
