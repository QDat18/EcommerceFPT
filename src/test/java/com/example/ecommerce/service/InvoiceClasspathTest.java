package com.example.ecommerce.service;

import org.junit.jupiter.api.Test;

class InvoiceClasspathTest {
    @Test
    void invoiceClasspathResourcesProduceReadableVietnamesePdf() throws Exception {
        InvoiceJarSmoke.verifyPdf(InvoiceJarSmoke.createPdf());
    }
}
