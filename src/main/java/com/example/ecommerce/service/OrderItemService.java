package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class OrderItemService {
    private final OrderRepository orders;
    private final ProductRepository products;
    private final UserRepository users;
    private final VoucherRepository vouchers;
    private final VoucherService voucherService;
    private final OrderMapper mapper;
    private final OrderStatusHistoryRepository history;
    private final OrderCategoryApprovalService categoryApprovals;

    @Transactional
    public OrderResponse add(Long id, Long productId, Integer quantity, String actor) {
        validateQuantity(quantity);
        Order order = editableOrder(id, actor);
        Product product = products.findById(productId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm: " + productId));
        requireActive(product);
        OrderItem item = order.getItems().stream().filter(i -> i.getProduct().getId().equals(productId)).findFirst().orElse(null);
        int next = quantity + (item == null ? 0 : item.getQuantity());
        if (next > 99) throw rule(HttpStatus.BAD_REQUEST, "QUANTITY_LIMIT_EXCEEDED", "Số lượng sau khi gộp vượt 99");
        adjustStock(product, quantity);
        if (item == null) {
            item = OrderItem.builder().product(product).categoryIdSnapshot(product.getCategory()==null?null:product.getCategory().getId()).unitPrice(product.getPrice()).build();
            order.addOrderItem(item);
        }
        setQuantity(item, next);
        return saveRecalculated(order,actor);
    }

    @Transactional
    public OrderResponse update(Long id, Long productId, Integer quantity, String actor) {
        validateQuantity(quantity);
        Order order = editableOrder(id, actor);
        OrderItem item = findItem(order, productId);
        requireActive(item.getProduct());
        adjustStock(item.getProduct(), quantity - item.getQuantity());
        setQuantity(item, quantity);
        return saveRecalculated(order,actor);
    }

    @Transactional
    public OrderResponse delete(Long id, Long productId, String actor) {
        Order order = editableOrder(id, actor);
        OrderItem item = findItem(order, productId);
        requireActive(item.getProduct());
        adjustStock(item.getProduct(), -item.getQuantity());
        order.getItems().remove(item);
        return saveRecalculated(order,actor);
    }

    private Order editableOrder(Long id, String actor) {
        Order order = orders.findForPayment(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng: " + id));
        User user = users.findByUsername(actor).orElseThrow(() -> new AccessDeniedException("Vui lòng đăng nhập"));
        if (user.getRole() != Role.ADMIN && (order.getCustomer().getUser() == null
                || !order.getCustomer().getUser().getId().equals(user.getId()))) throw new AccessDeniedException("Đơn hàng không thuộc tài khoản này");
        if (order.getStatus() != OrderStatus.PENDING) throw rule(HttpStatus.CONFLICT, "ORDER_NOT_EDITABLE", "Chỉ sửa item khi đơn hàng PENDING");
        return order;
    }

    private OrderItem findItem(Order order, Long productId) {
        return order.getItems().stream().filter(i -> i.getProduct().getId().equals(productId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy item: " + productId));
    }

    public static void validateQuantity(Integer quantity) {
        if (quantity == null || quantity < 1 || quantity > 99) throw rule(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "quantity phải từ 1 đến 99");
    }

    public static void requireActive(Product product) {
        if (!"ACTIVE".equalsIgnoreCase(product.getStatus())) throw rule(HttpStatus.BAD_REQUEST, "PRODUCT_INACTIVE", "Sản phẩm " + product.getId() + " không ACTIVE");
    }

    public static void adjustStock(Product product, int delta) {
        if (delta > product.getStock()) throw rule(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                "Sản phẩm " + product.getId() + " chỉ còn " + product.getStock() + ", yêu cầu " + delta);
        product.setStock(product.getStock() - delta);
    }

    private void setQuantity(OrderItem item, int quantity) {
        item.setQuantity(quantity);
        item.setSubtotal(item.getUnitPrice().multiply(BigDecimal.valueOf(quantity)));
    }

    private OrderResponse saveRecalculated(Order order,String actor) {
        BigDecimal subtotal = order.getItems().stream().map(OrderItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = BigDecimal.ZERO;
        if (order.getVoucherCode() != null) {
            Voucher voucher = vouchers.findByCodeIgnoreCase(order.getVoucherCode())
                    .orElseThrow(() -> new DataConstraintException("Voucher của đơn hàng không còn tồn tại"));
            discount = voucherService.calculateDiscount(voucher, subtotal);
        }
        order.setDiscountAmount(discount);
        order.setTotalAmount(subtotal.subtract(discount).max(BigDecimal.ZERO));
        if("APPROVED".equals(order.getApprovalStatus())){
            order.setApprovalStatus("PENDING");order.setApprovedBy(null);order.setApprovedAt(null);
            history.save(OrderStatusHistory.builder().order(order).previousStatus(OrderStatus.PENDING).newStatus(OrderStatus.PENDING).reason("ORDER_APPROVAL_INVALIDATED").changedBy(actor).createdAt(java.time.Instant.now()).build());
        }
        orders.saveAndFlush(order);
        categoryApprovals.rebuild(order,true);
        return mapper.toResponse(order);
    }

    private static BusinessRuleException rule(HttpStatus status, String code, String message) {
        return new BusinessRuleException(status, code, message);
    }
}
