package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.order.InvoiceExportRequest;
import com.example.ecommerce.dto.response.InvoiceItemResponse;
import com.example.ecommerce.dto.response.InvoiceResponse;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderApprovalHistory;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.OrderApprovalHistoryRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.InvoiceService;
import com.example.ecommerce.service.render.InvoicePdfRenderer;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvoiceServiceImpl implements InvoiceService {

    private final InvoicePdfRenderer pdfRenderer;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderApprovalHistoryRepository orderApprovalHistoryRepository;
    private final com.example.ecommerce.service.OrderCategoryApprovalService categoryApprovals;

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getInvoiceData(Long orderId, InvoiceExportRequest request, String currentUsername) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + orderId));

        verifyInvoiceAccess(order, currentUsername);

        String sellerName = resolveSellerName(orderId);
        List<InvoiceItemResponse> items = mapInvoiceItems(order);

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
                .approvalDate(order.getPaidAt() == null ? null : order.getPaidAt().atOffset(java.time.ZoneOffset.UTC)
                        .atZoneSameInstant(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDateTime())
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

        return pdfRenderer.render(data);
    }

    private void verifyInvoiceAccess(Order order, String currentUsername) {
        if(StringUtils.hasText(currentUsername))categoryApprovals.requireRead(order,currentUsername);
        if (StringUtils.hasText(currentUsername)) {
            User user = userRepository.findByUsername(currentUsername).orElse(null);
            if (user != null && user.getRole() == Role.USER) {
                if (order.getCustomer() == null || order.getCustomer().getUser() == null
                        || !order.getCustomer().getUser().getId().equals(user.getId())) {
                    throw new AccessDeniedException("Bạn không có quyền truy cập hóa đơn của đơn hàng này.");
                }
            }
        }
    }

    private String resolveSellerName(Long orderId) {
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

        return sellerName;
    }

    private List<InvoiceItemResponse> mapInvoiceItems(Order order) {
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

        return items;
    }
}
