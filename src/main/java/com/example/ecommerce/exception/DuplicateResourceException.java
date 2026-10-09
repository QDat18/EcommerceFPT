package com.example.ecommerce.exception;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class DuplicateResourceException extends RuntimeException {
    private final String code;
    private final Map<String, String> errors;

    public DuplicateResourceException(String message) {
        super(message);
        this.code = "DUPLICATE_RESOURCE";
        this.errors = null;
    }

    public DuplicateResourceException(String code, Map<String, String> errors) {
        super(String.join("; ", errors.values()));
        this.code = code;
        this.errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
    }

    public String getCode() { return code; }
    public Map<String, String> getErrors() { return errors; }
}
