package com.example.ecommerce.service;

import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.*;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.*;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.dto.response.OrderResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OrderCategoryApprovalService {

    private final JdbcTemplate jdbc;
    private final OrderRepository orders;
    private final UserRepository users;
    private final OrderMapper mapper;
    private final OrderStatusHistoryRepository history;
    private final OrderApprovalHistoryRepository audit;
    private final OrderStateTransitionService states;
    private final OrderNotificationService notifications;
    private final VoucherRepository vouchers;
    private final VoucherService voucherService;

    public record Group(Long id, Long categoryId, String categoryName, Long assignedUserId, String assignedUsername, String status, String decidedBy, Instant decidedAt, String note, List<Long> productIds) {}

    /**
     * Called after items are flushed, with the order lock held for edits.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void rebuild(Order order, boolean reset) {
        Map<Long, String> selected = new LinkedHashMap<>();
        for (var item : order.getItems()) {
            selected.put(item.getCategoryIdSnapshot(), item.getCategoryIdSnapshot() == null ? "Chưa có danh mục" : item.getProduct().getCategory().getName());
        }
        var existing = jdbc.queryForList("SELECT id,category_id FROM order_category_approval WHERE order_id=?", order.getId());
        for (var row : existing) {
            if (!selected.containsKey((Long) row.get("category_id"))) {
                jdbc.update("DELETE FROM order_category_approval WHERE id=?", row.get("id"));
            }
        }
        for (var entry : selected.entrySet()) {
            jdbc.update("INSERT INTO order_category_approval(order_id,category_id,category_name,assigned_user_id) VALUES(?,?,?,(SELECT user_id FROM category_manager WHERE category_id=?)) ON CONFLICT(order_id,category_id) DO NOTHING", order.getId(), entry.getKey(), entry.getValue(), entry.getKey());
        }
        if (reset) {
            jdbc.update("UPDATE order_category_approval SET status='PENDING',decided_by=NULL,decided_at=NULL,note=NULL WHERE order_id=?", order.getId());
            order.setApprovalStatus("PENDING");
            order.setApprovedBy(null);
            order.setApprovedAt(null);
        }
    }

    public List<Group> rows(Long orderId) {
        return jdbc.query("SELECT g.*,u.username FROM order_category_approval g LEFT JOIN users u ON u.id=g.assigned_user_id WHERE g.order_id=? ORDER BY g.id", (r, n) -> new Group(r.getLong("id"), r.getObject("category_id", Long.class), r.getString("category_name"), r.getObject("assigned_user_id", Long.class), r.getString("username"), r.getString("status"), r.getString("decided_by"), r.getTimestamp("decided_at") == null ? null : r.getTimestamp("decided_at").toInstant(), r.getString("note"), jdbc.queryForList("SELECT product_id FROM order_item WHERE order_id=? AND category_id_snapshot IS NOT DISTINCT FROM ? ORDER BY product_id", Long.class, orderId, r.getObject("category_id", Long.class))), orderId);
    }

    @Transactional(readOnly = true)
    public List<Group> list(Long orderId, String username) {
        var order = orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng."));
        requireRead(order, username);
        return rows(orderId);
    }

    public void requireRead(Order order, String username) {
        var actor = actor(username);
        if (actor.getRole() == Role.USER && (order.getCustomer().getUser() == null || !actor.getId().equals(order.getCustomer().getUser().getId()))) {
            throw new AccessDeniedException("Đơn hàng không thuộc tài khoản này.");
        }
        if (actor.getRole() == Role.PRODUCT_OWNER && !Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM order_category_approval WHERE order_id=? AND assigned_user_id=?)", Boolean.class, order.getId(), actor.getId()))) {
            throw new AccessDeniedException("Bạn không được phân công duyệt đơn hàng này.");
        }
    }

    @Transactional
    public OrderResponse decide(Long orderId, Long groupId, boolean approve, String note, String username) {
        var actor = actor(username);
        var order = locked(orderId);
        var group = rows(orderId).stream().filter(g -> g.id().equals(groupId)).findFirst().orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhóm duyệt trong đơn."));
        if (actor.getRole() != Role.ADMIN && (actor.getRole() != Role.PRODUCT_OWNER || !actor.getId().equals(group.assignedUserId()))) {
            throw new AccessDeniedException("Chỉ PO được giao hoặc ADMIN được quyết định nhóm này.");
        }
        if (!"PENDING".equals(group.status())) {
            if (approve && "APPROVED".equals(group.status())) {
                return mapper.toResponse(order);
            }
            throw rule("GROUP_ALREADY_DECIDED", "Nhóm đã có quyết định; vui lòng tải lại.");
        }
        if (!approve && (note == null || note.isBlank())) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Cần nhập lý do từ chối.");
        }
        jdbc.update("UPDATE order_category_approval SET status=?,decided_by=?,decided_at=CURRENT_TIMESTAMP,note=? WHERE id=?", approve ? "APPROVED" : "REJECTED", username, note, groupId);
        record(order, actor, approve ? "CATEGORY_APPROVED" : "CATEGORY_REJECTED", "Danh mục " + group.categoryName() + ": " + (note == null ? "Đồng ý duyệt" : note));
        if (!approve) {
            var currentGroups = rows(orderId);
            boolean hasNonRejected = currentGroups.stream().anyMatch(g -> "APPROVED".equals(g.status()) || "PENDING".equals(g.status()));
            if (!hasNonRejected) {
                states.transition(order, OrderStatus.CANCELLED, "ALL_CATEGORIES_REJECTED", username);
                notifications.record(order, OrderStatus.CANCELLED, false);
            } else {
                order.setApprovalStatus("PENDING");
            }
        } else {
            aggregate(order, username);
        }
        return mapper.toResponse(orders.saveAndFlush(order));
    }

    @Transactional
    public OrderResponse proceedApproved(Long orderId, String username) {
        var actor = actor(username);
        var order = locked(orderId);
        if (actor.getRole() != Role.ADMIN && (order.getCustomer().getUser() == null || !actor.getId().equals(order.getCustomer().getUser().getId()))) {
            throw new AccessDeniedException("Đơn hàng không thuộc tài khoản này.");
        }
        var groups = rows(orderId);
        boolean hasApproved = groups.stream().anyMatch(g -> "APPROVED".equals(g.status()));
        boolean hasRejected = groups.stream().anyMatch(g -> "REJECTED".equals(g.status()));
        if (!hasApproved || !hasRejected) {
            throw rule("INVALID_PARTIAL_APPROVAL_STATE", "Đơn hàng phải có ít nhất 1 nhóm đã duyệt và 1 nhóm bị từ chối để thực hiện mua một phần.");
        }

        Set<Long> rejectedCategoryIds = groups.stream()
                .filter(g -> "REJECTED".equals(g.status()))
                .map(Group::categoryId)
                .collect(java.util.stream.Collectors.toSet());

        List<OrderItem> toRemove = new ArrayList<>();
        for (OrderItem item : order.getItems()) {
            if (rejectedCategoryIds.contains(item.getCategoryIdSnapshot())) {
                toRemove.add(item);
                Product product = item.getProduct();
                product.setStock(product.getStock() + item.getQuantity());
            }
        }
        if (toRemove.isEmpty()) {
            throw rule("NO_ITEMS_TO_REMOVE", "Không tìm thấy sản phẩm thuộc nhóm bị từ chối.");
        }
        order.getItems().removeAll(toRemove);

        jdbc.update("DELETE FROM order_category_approval WHERE order_id=? AND status='REJECTED'", orderId);

        java.math.BigDecimal subtotal = order.getItems().stream()
                .map(OrderItem::getSubtotal)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        java.math.BigDecimal discount = java.math.BigDecimal.ZERO;
        if (order.getVoucherCode() != null) {
            var voucher = vouchers.findByCodeIgnoreCase(order.getVoucherCode()).orElse(null);
            if (voucher != null) {
                discount = voucherService.calculateDiscount(voucher, subtotal);
            }
        }
        order.setDiscountAmount(discount);
        order.setTotalAmount(subtotal.subtract(discount).max(java.math.BigDecimal.ZERO));

        var remainingGroups = rows(orderId);
        if (!remainingGroups.isEmpty() && remainingGroups.stream().allMatch(g -> "APPROVED".equals(g.status()))) {
            order.setApprovalStatus("APPROVED");
            order.setApprovedBy(username);
            order.setApprovedAt(Instant.now());
        }

        record(order, actor, "PARTIAL_APPROVAL_ACCEPTED", "Khách hàng đồng ý tiếp tục mua các sản phẩm đã được duyệt");
        return mapper.toResponse(orders.saveAndFlush(order));
    }

    @Transactional
    public OrderResponse approveAll(Long orderId, String username) {
        var actor = actor(username);
        if (actor.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("PO chỉ duyệt nhóm được giao, không duyệt toàn đơn.");
        }
        var order = locked(orderId);
        var groups = rows(orderId);
        if (groups.isEmpty()) {
            throw rule("ORDER_NOT_APPROVABLE", "Đơn chưa có nhóm duyệt.");
        }
        for (var group : groups) {
            if ("PENDING".equals(group.status())) {
                jdbc.update("UPDATE order_category_approval SET status='APPROVED',decided_by=?,decided_at=CURRENT_TIMESTAMP,note='ADMIN duyệt thay' WHERE id=?", username, group.id());
                record(order, actor, "CATEGORY_APPROVED", "ADMIN duyệt thay danh mục " + group.categoryName());
            }
        }
        aggregate(order, username);
        return mapper.toResponse(orders.saveAndFlush(order));
    }

    private void aggregate(Order order, String username) {
        var groups = rows(order.getId());
        if (!groups.isEmpty() && groups.stream().allMatch(g -> "APPROVED".equals(g.status())) && !"APPROVED".equals(order.getApprovalStatus())) {
            order.setApprovalStatus("APPROVED");
            order.setApprovedBy(username);
            order.setApprovedAt(Instant.now());
            history.save(OrderStatusHistory.builder().order(order).previousStatus(OrderStatus.PENDING).newStatus(OrderStatus.PENDING).reason("ORDER_APPROVED").changedBy(username).createdAt(Instant.now()).build());
        }
    }

    private void record(Order order, User actor, String action, String note) {
        history.save(OrderStatusHistory.builder().order(order).previousStatus(OrderStatus.PENDING).newStatus(OrderStatus.PENDING).reason(action).changedBy(actor.getUsername()).createdAt(Instant.now()).build());
        audit.save(OrderApprovalHistory.builder().order(order).user(actor).username(actor.getUsername()).role(actor.getRole().name()).previousStatus(OrderStatus.PENDING).newStatus(OrderStatus.PENDING).action(action).note(note.substring(0, Math.min(note.length(), 500))).build());
    }

    private User actor(String username) {
        var user = users.findByUsername(username).orElseThrow(() -> new AccessDeniedException("Vui lòng đăng nhập."));
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new AccessDeniedException("Tài khoản không hoạt động.");
        
        }return user;
    }

    private Order locked(Long id) {
        var order = orders.findForPayment(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng."));
        if (order.getStatus() != OrderStatus.PENDING || order.getPaidAt() != null || order.getItems().isEmpty() || order.getTotalAmount().signum() <= 0) {
            throw rule("ORDER_NOT_APPROVABLE", "Chỉ duyệt đơn PENDING có sản phẩm và số tiền dương.");
        
        }return order;
    }

    private BusinessRuleException rule(String code, String message) {
        return new BusinessRuleException(HttpStatus.CONFLICT, code, message);
    }
}
