package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.order.InvoiceExportRequest;
import com.example.ecommerce.dto.response.InvoiceResponse;

public interface InvoiceService {

    InvoiceResponse getInvoiceData(Long orderId, InvoiceExportRequest request, String currentUsername);

    byte[] generateInvoicePdf(Long orderId, InvoiceExportRequest request, String currentUsername);
}
