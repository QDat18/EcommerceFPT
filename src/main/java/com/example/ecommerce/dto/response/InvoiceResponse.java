package com.example.ecommerce.dto.response;

import com.example.ecommerce.enums.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResponse {
    private String invoiceNumber;
    private Long orderId;
    private OrderStatus orderStatus;
    private String customerName;
    private String customerEmail;
    private String companyName;
    private String taxCode;
    private String sellerName;
    private String sellerEmail;
    private LocalDateTime orderDate;
    private LocalDateTime approvalDate;
    private List<InvoiceItemResponse> items;
    private BigDecimal totalAmount;
    private String note;
    private String downloadUrl;

}
