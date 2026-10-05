package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.order.InvoiceExportRequest;
import com.example.ecommerce.dto.response.InvoiceItemResponse;
import com.example.ecommerce.dto.response.InvoiceResponse;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderApprovalHistory;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.OrderApprovalHistoryRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.InvoiceService;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceServiceImpl implements InvoiceService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderApprovalHistoryRepository orderApprovalHistoryRepository;

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getInvoiceData(Long orderId, InvoiceExportRequest request, String currentUsername) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        if (StringUtils.hasText(currentUsername)) {
            User user = userRepository.findByUsername(currentUsername).orElse(null);
            if (user != null && user.getRole() == Role.USER) {
                if (order.getCustomer() == null || order.getCustomer().getUser() == null
                        || !order.getCustomer().getUser().getId().equals(user.getId())) {
                    throw new AccessDeniedException("Bạn không có quyền truy cập hóa đơn của đơn hàng này.");
                }
            }
        }

        // Removed restriction on unpaid/unconfirmed orders to allow proforma invoices
        String sellerName = "Hệ thống E-Commerce";
        List<OrderApprovalHistory> histories = orderApprovalHistoryRepository.findByOrderIdOrderByCreatedAtDesc(orderId);
        if (histories != null && !histories.isEmpty()) {
            for (OrderApprovalHistory h : histories) {
                if (StringUtils.hasText(h.getUsername())) {
                    sellerName = h.getUsername() + " (" + (StringUtils.hasText(h.getRole()) ? h.getRole() : "PO") + ")";
                    break;
                }
            }
        }

        List<InvoiceItemResponse> items = new ArrayList<>();
        if (order.getItems() != null) {
            items = order.getItems().stream()
                    .map(item -> InvoiceItemResponse.builder()
                            .productId(item.getProduct() != null ? item.getProduct().getId() : null)
                            .productName(item.getProduct() != null ? item.getProduct().getName() : "")
                            .quantity(item.getQuantity())
                            .unitPrice(item.getUnitPrice())
                            .subtotal(item.getSubtotal())
                            .build())
                    .toList();
        }

        return InvoiceResponse.builder()
                .invoiceNumber("INV-ORD-" + order.getId())
                .orderId(order.getId())
                .orderStatus(order.getStatus())
                .customerName(order.getCustomer() != null ? order.getCustomer().getName() : null)
                .customerEmail(order.getCustomer() != null ? order.getCustomer().getEmail() : null)
                .companyName(request != null ? request.getCompanyName() : null)
                .taxCode(request != null ? request.getTaxCode() : null)
                .sellerName(sellerName)
                .orderDate(order.getCreatedAt())
                .approvalDate(order.getPaidAt())
                .items(items)
                .totalAmount(order.getTotalAmount())
                .note(request != null ? request.getNote() : null)
                .downloadUrl("/api/orders/" + order.getId() + "/invoice")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generateInvoicePdf(Long orderId, InvoiceExportRequest request, String currentUsername) {
        InvoiceResponse data = getInvoiceData(orderId, request, currentUsername);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            com.lowagie.text.Document document = new com.lowagie.text.Document();
            com.lowagie.text.pdf.PdfWriter.getInstance(document, out);
            document.open();

            // Register font for Vietnamese
            com.lowagie.text.FontFactory.defaultEncoding = com.lowagie.text.pdf.BaseFont.IDENTITY_H;
            com.lowagie.text.FontFactory.defaultEmbedding = true;
            com.lowagie.text.FontFactory.register("src/main/resources/fonts/arial.ttf", "Arial");

            // Read HTML template
            String htmlTemplate = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("src/main/resources/templates/invoice-template.html")), java.nio.charset.StandardCharsets.UTF_8);

            // Replace placeholders
            htmlTemplate = htmlTemplate.replace("{{invoiceNumber}}", data.getInvoiceNumber() != null ? data.getInvoiceNumber() : "");
            htmlTemplate = htmlTemplate.replace("{{orderDate}}", data.getOrderDate() != null ? data.getOrderDate().toString() : "");
            htmlTemplate = htmlTemplate.replace("{{approvalDate}}", data.getApprovalDate() != null ? data.getApprovalDate().toString() : "");
            htmlTemplate = htmlTemplate.replace("{{customerName}}", data.getCustomerName() != null ? data.getCustomerName() : "");
            htmlTemplate = htmlTemplate.replace("{{customerEmail}}", data.getCustomerEmail() != null ? data.getCustomerEmail() : "");
            htmlTemplate = htmlTemplate.replace("{{companyName}}", StringUtils.hasText(data.getCompanyName()) ? data.getCompanyName() : "");
            htmlTemplate = htmlTemplate.replace("{{taxCode}}", StringUtils.hasText(data.getTaxCode()) ? "MST: " + data.getTaxCode() : "");
            htmlTemplate = htmlTemplate.replace("{{totalAmount}}", data.getTotalAmount() != null ? data.getTotalAmount().toString() : "0");
            
            StringBuilder itemsHtml = new StringBuilder();
            if (data.getItems() != null) {
                for (InvoiceItemResponse item : data.getItems()) {
                    itemsHtml.append("<tr>");
                    itemsHtml.append("<td>").append(item.getProductName() != null ? item.getProductName() : "").append("</td>");
                    itemsHtml.append("<td align=\"right\">").append(item.getQuantity()).append("</td>");
                    itemsHtml.append("<td align=\"right\">").append(item.getUnitPrice()).append("</td>");
                    itemsHtml.append("<td align=\"right\">").append(item.getSubtotal()).append("</td>");
                    itemsHtml.append("</tr>");
                }
            }
            htmlTemplate = htmlTemplate.replace("{{items}}", itemsHtml.toString());

            // Parse HTML to PDF
            com.lowagie.text.html.simpleparser.StyleSheet styles = new com.lowagie.text.html.simpleparser.StyleSheet();
            styles.loadTagStyle("body", "face", "Arial");
            styles.loadTagStyle("body", "encoding", com.lowagie.text.pdf.BaseFont.IDENTITY_H);

            com.lowagie.text.html.simpleparser.HTMLWorker worker = new com.lowagie.text.html.simpleparser.HTMLWorker(document);
            worker.setStyleSheet(styles);
            worker.parse(new java.io.StringReader(htmlTemplate));

            // Manually add stamp image
            try {
                com.lowagie.text.Image stamp = com.lowagie.text.Image.getInstance(java.nio.file.Paths.get("src/main/resources/stamp.jpg").toAbsolutePath().toString());
                stamp.scaleToFit(120, 120);
                stamp.setAbsolutePosition(350, document.bottom() + 10);
                document.add(stamp);
            } catch (Exception e) {
                log.warn("Không thể tải ảnh con dấu đỏ: {}", e.getMessage());
            }

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Lỗi sinh file PDF hóa đơn bằng HTML: {}", e.getMessage(), e);
            throw new RuntimeException("Không thể tạo file PDF hóa đơn: " + e.getMessage(), e);
        }
    }
}
