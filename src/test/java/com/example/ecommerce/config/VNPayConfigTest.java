package com.example.ecommerce.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VNPayConfigTest {
    @Test
    void missingSigningSecretFailsClosed() {
        VNPayConfig config = new VNPayConfig();
        assertThrows(IllegalStateException.class, () -> config.hmacSHA512("", "payment"));
        assertThrows(IllegalStateException.class, () -> config.hmacSHA512(null, "payment"));
    }
}
