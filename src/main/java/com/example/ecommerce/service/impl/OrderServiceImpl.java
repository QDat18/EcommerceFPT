package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.order.CreateOrderRequest;
import com.example.ecommerce.dto.request.order.OrderItemRequest;
import com.example.ecommerce.dto.request.order.UpdateOrderStatusRequest;
import com.example.ecommerce.dto.response.OrderApprovalHistoryResponse;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.OrderApprovalHistoryRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.PurchaseTicketRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.OrderNotificationService;
import com.example.ecommerce.service.OrderService;
import com.example.ecommerce.service.PurchaseTicketService;
import com.example.ecommerce.service.VoucherService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrderApprovalHistoryRepository orderApprovalHistoryRepository;
    private final PurchaseTicketRepository purchaseTicketRepository;
    private final PurchaseTicketService purchaseTicketService;
    private final OrderMapper orderMapper;
    private final OrderNotificationService orderNotificationService;
    private final VoucherService voucherService;
    private final com.example.ecommerce.service.OrderStateTransitionService states;
    private final com.example.ecommerce.repository.OrderStatusHistoryRepository statusHistory;
    private final com.example.ecommerce.service.OrderCategoryApprovalService categoryApprovals;

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        return createOrder(request, null);
    }

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, String currentUsername) {
        User currentUser = findCurrentUser(currentUsername);
        Customer customer = resolveCustomer(request, currentUser);

        Order order = Order.builder()
                .customer(customer)
                .status(OrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal totalAmount = addItemsAndReserveStock(order, request.getItems());
        totalAmount = applyVoucher(order, request.getVoucherCode(), totalAmount);

        order.setTotalAmount(totalAmount);
        Order savedOrder = orderRepository.save(order);
        orderRepository.flush();
        categoryApprovals.rebuild(savedOrder, false);

        recordOrderCreation(savedOrder, currentUser, customer);

        orderNotificationService.record(savedOrder, OrderStatus.PENDING, true);

        return orderMapper.toResponse(savedOrder);
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(Long id, OrderStatus newStatus) {
        UpdateOrderStatusRequest request = UpdateOrderStatusRequest.builder()
                .status(newStatus)
                .note("Cập nhật trạng thái đơn hàng sang: " + newStatus)
                .build();
        return updateOrderStatus(id, request, null);
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(Long id, UpdateOrderStatusRequest request, String currentUsername) {
        User currentUser = requireStatusEditor(currentUsername);

        Order order = orderRepository.findForPayment(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng có ID: " + id));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getStatus();

        if (currentUser != null && currentUser.getRole() == Role.PRODUCT_OWNER
                && !((currentStatus == OrderStatus.PENDING && newStatus == OrderStatus.CANCELLED)
                || (currentStatus == OrderStatus.PAID && newStatus == OrderStatus.CONFIRMED)
                || (currentStatus == OrderStatus.CONFIRMED && newStatus == OrderStatus.COMPLETED))) {
            if (newStatus != OrderStatus.CANCELLED && newStatus != OrderStatus.CONFIRMED && newStatus != OrderStatus.COMPLETED) {
                throw new AccessDeniedException("Product Owner chỉ được hủy, xác nhận hoặc hoàn thành đơn.");
            }
            throw new com.example.ecommerce.exception.BusinessRuleException(org.springframework.http.HttpStatus.CONFLICT,
                    "INVALID_ORDER_TRANSITION", "Không được chuyển " + currentStatus + " sang " + newStatus);
        }

        validateStatusChange(order, currentStatus, request);

        states.transition(order, newStatus, request.getNote(), currentUsername);
        Order updatedOrder = orderRepository.save(order);
        synchronizeTicketsForAdminOverride(updatedOrder, newStatus, currentUsername);

        recordStatusChange(updatedOrder, currentUser, currentUsername, currentStatus, request);

        orderNotificationService.record(updatedOrder, newStatus, false);

        return orderMapper.toResponse(updatedOrder);
    }

    @Override
    @Transactional
    public OrderResponse cancelOrderByUser(Long orderId, String currentUsername) {
        Order order = orderRepository.findForPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Đơn hàng không tồn tại: " + orderId));

        User currentUser = null;
        if (currentUsername != null) {
            currentUser = userRepository.findByUsername(currentUsername).orElse(null);
        }

        // Verify ownership
        boolean isAdmin = currentUser != null && currentUser.getRole() == Role.ADMIN;
        if (!isAdmin && (currentUser == null || !order.getCustomer().getUser().getId().equals(currentUser.getId()))) {
            throw new AccessDeniedException("Bạn không có quyền hủy đơn hàng này.");
        }

        OrderStatus currentStatus = order.getStatus();
        if (currentStatus != OrderStatus.PENDING) {
            throw new DataConstraintException("Chỉ có thể hủy đơn hàng đang chờ duyệt. Vui lòng liên hệ Admin.");
        }

        states.transition(order, OrderStatus.CANCELLED, "USER_CANCELLED", currentUsername);
        Order updatedOrder = orderRepository.save(order);
        synchronizeTicketsForAdminOverride(updatedOrder, OrderStatus.CANCELLED, currentUsername);

        // Save history
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(updatedOrder)
                .user(currentUser)
                .username(currentUsername)
                .role(currentUser != null ? currentUser.getRole().name() : "USER")
                .previousStatus(currentStatus)
                .newStatus(OrderStatus.CANCELLED)
                .action("CANCEL")
                .note("Người mua tự hủy đơn hàng")
                .build();
        orderApprovalHistoryRepository.save(history);

        orderNotificationService.record(updatedOrder, OrderStatus.CANCELLED, false);

        return orderMapper.toResponse(updatedOrder);
    }

    private User currentPO() {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return null;

        }
        var user = userRepository.findByUsername(auth.getName()).orElse(null);
        return user != null && user.getRole() == Role.PRODUCT_OWNER ? user : null;
    }

    private User findCurrentUser(String currentUsername) {
        return StringUtils.hasText(currentUsername)
                ? userRepository.findByUsername(currentUsername).orElse(null) : null;
    }

    private Customer resolveCustomer(CreateOrderRequest request, User currentUser) {
        Customer customer;
        if (request.getCustomerId() != null) {
            customer = customerRepository.findById(request.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy khách hàng có ID: " + request.getCustomerId()));

            if (currentUser != null && currentUser.getRole() == Role.USER) {
                if (customer.getUser() != null && !customer.getUser().getId().equals(currentUser.getId())) {
                    throw new DataConstraintException("Bạn không có quyền tạo đơn hàng cho khách hàng khác.");
                }
                if (customer.getUser() == null) {
                    customer.setUser(currentUser);
                    customerRepository.save(customer);
                }
            }
        } else {
            // Không truyền customerId: Tự động lấy Customer theo User đang đăng nhập
            if (currentUser == null) {
                throw new DataConstraintException("Vui lòng cung cấp ID khách hàng hoặc đăng nhập để tiếp tục.");
            }
            final User userRef = currentUser;
            customer = customerRepository.findByUserId(currentUser.getId())
                    .orElseGet(() -> {
                        String defaultEmail = userRef.getUsername().toLowerCase() + "@ecommerce.local";
                        Customer newCustomer = Customer.builder()
                                .name(userRef.getUsername())
                                .email(defaultEmail)
                                .status("ACTIVE")
                                .user(userRef)
                                .build();
                        return customerRepository.save(newCustomer);
                    });
        }

        if ("INACTIVE".equalsIgnoreCase(customer.getStatus())) {
            throw new DataConstraintException("Khách hàng này đã bị vô hiệu hóa (INACTIVE), không thể tạo đơn hàng.");
        }

        return customer;
    }

    private BigDecimal addItemsAndReserveStock(Order order, List<OrderItemRequest> items) {
        BigDecimal totalAmount = BigDecimal.ZERO;

        Map<Long, Integer> merged = new java.util.LinkedHashMap<>();
        for (OrderItemRequest item : items) {
            com.example.ecommerce.service.OrderItemService.validateQuantity(item.getQuantity());
            int quantity = merged.getOrDefault(item.getProductId(), 0) + item.getQuantity();
            if (quantity > 99) {
                throw new com.example.ecommerce.exception.BusinessRuleException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "QUANTITY_LIMIT_EXCEEDED", "Số lượng sau khi gộp vượt 99");
            }
            merged.put(item.getProductId(), quantity);
        }
        items = merged.entrySet().stream().map(e -> OrderItemRequest.builder().productId(e.getKey()).quantity(e.getValue()).build()).toList();
        List<Long> productIds = items.stream()
                .map(OrderItemRequest::getProductId)
                .toList();

        List<Product> products = productRepository.findAllById(productIds);
        Map<Long, Product> productMap = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        for (OrderItemRequest itemReq : items) {
            Product product = productMap.get(itemReq.getProductId());
            validateRequestedProduct(product, itemReq);
            OrderItem orderItem = buildOrderItem(product, itemReq);
            order.addOrderItem(orderItem);
            totalAmount = totalAmount.add(orderItem.getSubtotal());

            // Trừ tồn kho sản phẩm (Optimistic Locking & Dirty checking)
            product.setStock(product.getStock() - itemReq.getQuantity());
        }
        return totalAmount;
    }

    private void validateRequestedProduct(Product product, OrderItemRequest itemReq) {
        if (product == null) {
            throw new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + itemReq.getProductId());
        }
        com.example.ecommerce.service.OrderItemService.requireActive(product);
        if (product.getStock() < itemReq.getQuantity()) {
            throw new com.example.ecommerce.exception.BusinessRuleException(
                    org.springframework.http.HttpStatus.CONFLICT, "INSUFFICIENT_STOCK",
                    "Sản phẩm " + product.getId() + " chỉ còn " + product.getStock() + ", yêu cầu " + itemReq.getQuantity());
        }

    }

    private OrderItem buildOrderItem(Product product, OrderItemRequest itemReq) {
        BigDecimal unitPrice = product.getPrice();
        BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
        return OrderItem.builder()
                .product(product)
                .categoryIdSnapshot(product.getCategory() == null ? null : product.getCategory().getId())
                .quantity(itemReq.getQuantity())
                .unitPrice(unitPrice)
                .subtotal(subtotal)
                .build();
    }

    private BigDecimal applyVoucher(Order order, String voucherCode, BigDecimal totalAmount) {
        // Apply voucher if present
        if (voucherCode != null && !voucherCode.isBlank()) {
            Voucher voucher = voucherService.reserveVoucher(voucherCode, totalAmount);
            BigDecimal discount = voucherService.calculateDiscount(voucher, totalAmount);
            totalAmount = totalAmount.subtract(discount);
            if (totalAmount.compareTo(BigDecimal.ZERO) < 0) {
                totalAmount = BigDecimal.ZERO;
            }
            order.setVoucherCode(voucher.getCode());
            order.setDiscountAmount(discount);
        }

        return totalAmount;
    }

    private void recordOrderCreation(Order savedOrder, User currentUser, Customer customer) {
        // Ghi lại lịch sử tạo đơn hàng (Audit Log)
        OrderApprovalHistory initialHistory = OrderApprovalHistory.builder()
                .order(savedOrder)
                .user(currentUser)
                .username(currentUser != null ? currentUser.getUsername() : customer.getName())
                .role(currentUser != null ? currentUser.getRole().name() : "USER")
                .previousStatus(null)
                .newStatus(OrderStatus.PENDING)
                .action("CREATE_ORDER")
                .note("Đơn hàng mới được tạo; chờ duyệt các nhóm danh mục.")
                .build();
        orderApprovalHistoryRepository.save(initialHistory);
    }

    private User requireStatusEditor(String currentUsername) {
        // ADMIN controls whole-order transitions. Keep legacy
        // internal calls without a principal; reject other authenticated roles.
        User currentUser = null;
        if (StringUtils.hasText(currentUsername)) {
            currentUser = userRepository.findByUsername(currentUsername).orElse(null);
            if (currentUser == null || currentUser.getRole() != Role.ADMIN) {
                throw new AccessDeniedException(
                        "Bạn không có quyền duyệt đơn hàng.");
            }
        }

        return currentUser;
    }

    private void validateStatusChange(Order order, OrderStatus currentStatus, UpdateOrderStatusRequest request) {
        OrderStatus newStatus = request.getStatus();
        if (newStatus == OrderStatus.PAID || newStatus == OrderStatus.AWAITING_PAYMENT) {
            throw new com.example.ecommerce.exception.BusinessRuleException(org.springframework.http.HttpStatus.CONFLICT,
                    "INVALID_ORDER_TRANSITION", "Chỉ checkout/callback được chuyển trạng thái thanh toán");
        }
        if (order.getPaidAt() != null && newStatus == OrderStatus.CANCELLED) {
            throw new DataConstraintException("Không thể hủy đơn đã thanh toán. Cần quy trình hoàn tiền riêng.");
        }

        // Kiểm tra tính hợp lệ khi chuyển đổi trạng thái (State Machine)
        validateStatusTransition(currentStatus, newStatus);

        // Bắt buộc phải có lý do/ghi chú khi từ chối hoặc trả lại đơn hàng
        if ((newStatus == OrderStatus.REJECTED || newStatus == OrderStatus.RETURNED)
                && !StringUtils.hasText(request.getNote())) {
            throw new DataConstraintException("Vui lòng cung cấp lý do/ghi chú khi "
                    + (newStatus == OrderStatus.REJECTED ? "từ chối" : "trả lại") + " đơn hàng.");
        }
    }

    private void recordStatusChange(Order updatedOrder, User currentUser, String currentUsername, OrderStatus currentStatus, UpdateOrderStatusRequest request) {
        OrderStatus newStatus = request.getStatus();
        String actionName = switch (newStatus) {
            case CONFIRMED ->
                "APPROVE";
            case REJECTED ->
                "REJECT";
            case RETURNED ->
                "RETURN";
            case COMPLETED ->
                "COMPLETE";
            case CANCELLED ->
                "CANCEL";
            case PENDING ->
                "RESUBMIT";
            case AWAITING_PAYMENT ->
                "CHECKOUT";
            case PAID ->
                "PAYMENT_SUCCESS";
        };

        // Ghi lại lịch sử phê duyệt / chuyển đổi trạng thái
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(updatedOrder)
                .user(currentUser)
                .username(currentUser != null ? currentUser.getUsername()
                        : (currentUsername != null ? currentUsername : "SYSTEM"))
                .role(currentUser != null ? currentUser.getRole().name() : "SYSTEM")
                .previousStatus(currentStatus)
                .newStatus(newStatus)
                .action(actionName)
                .note(StringUtils.hasText(request.getNote()) ? request.getNote()
                        : "Chuyển trạng thái từ " + currentStatus + " sang " + newStatus)
                .build();
        orderApprovalHistoryRepository.save(history);
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {
        states.requireAllowed(current, next);
    }

    private void synchronizeTicketsForAdminOverride(Order order, OrderStatus newStatus, String username) {
        List<PurchaseTicket> tickets = purchaseTicketRepository.findByOrderId(order.getId());
        for (PurchaseTicket ticket : tickets) {
            switch (newStatus) {
                case CONFIRMED -> {
                    if (ticket.getStatus() == com.example.ecommerce.enums.TicketStatus.PENDING) {
                        ticket.setStatus(com.example.ecommerce.enums.TicketStatus.APPROVED);
                        ticket.setPoNote("Được người xử lý " + username + " phê duyệt trực tiếp trên đơn hàng.");
                    }
                }
                case RETURNED -> {
                    if (ticket.getStatus() == com.example.ecommerce.enums.TicketStatus.PENDING) {
                        ticket.setStatus(com.example.ecommerce.enums.TicketStatus.RETURNED);
                        ticket.setPoNote("Người xử lý " + username + " trả lại đơn hàng để bổ sung thông tin.");
                    }
                }
                case REJECTED, CANCELLED -> {
                    if (ticket.getStatus() != com.example.ecommerce.enums.TicketStatus.REJECTED
                            && ticket.getStatus() != com.example.ecommerce.enums.TicketStatus.CANCELLED) {
                        ticket.setStatus(newStatus == OrderStatus.REJECTED
                                ? com.example.ecommerce.enums.TicketStatus.REJECTED
                                : com.example.ecommerce.enums.TicketStatus.CANCELLED);
                        ticket.setPoNote("Ticket được đóng bởi người xử lý " + username + " cùng trạng thái đơn hàng.");
                    }
                }
                default -> {
                    // PENDING/COMPLETED không cần thay đổi quyết định ticket hiện có.
                }
            }
            purchaseTicketRepository.save(ticket);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        return getOrderById(id, null);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id, String currentUsername) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng có ID: " + id));

        if (StringUtils.hasText(currentUsername)) {
            categoryApprovals.requireRead(order, currentUsername);
            User currentUser = userRepository.findByUsername(currentUsername).orElse(null);
            if (currentUser != null && currentUser.getRole() == Role.USER) {
                Customer orderCustomer = order.getCustomer();
                if (orderCustomer.getUser() == null || !orderCustomer.getUser().getId().equals(currentUser.getId())) {
                    throw new AccessDeniedException("Bạn không có quyền xem thông tin đơn hàng này.");
                }
            }
        }

        return orderMapper.toResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrders(OrderStatus status, Pageable pageable) {
        var po = currentPO();
        if (po != null) {
            return orderRepository.findAssigned(po.getId(), status, null, pageable).map(orderMapper::toResponse);
        }
        if (status != null) {
            return orderRepository.findByStatus(status, pageable).map(orderMapper::toResponse);
        }
        return orderRepository.findAll(pageable).map(orderMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByCustomerId(Long customerId, OrderStatus status, Pageable pageable) {
        var po = currentPO();
        if (po != null) {
            return orderRepository.findAssigned(po.getId(), status, customerId, pageable).map(orderMapper::toResponse);
        }
        if (status != null) {
            return orderRepository.findByCustomerIdAndStatus(customerId, status, pageable).map(orderMapper::toResponse);
        }
        return orderRepository.findByCustomerId(customerId, pageable).map(orderMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getMyOrders(OrderStatus status, Pageable pageable, String currentUsername) {
        Customer customer = customerRepository.findByUserUsername(currentUsername)
                .orElse(null);

        if (customer == null) {
            return Page.empty(pageable);
        }

        if (status != null) {
            return orderRepository.findByCustomerIdAndStatus(customer.getId(), status, pageable)
                    .map(orderMapper::toResponse);
        }
        return orderRepository.findByCustomerId(customer.getId(), pageable).map(orderMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderApprovalHistoryResponse> getOrderApprovalHistory(Long orderId, String currentUsername) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng có ID: " + orderId));

        if (StringUtils.hasText(currentUsername)) {
            categoryApprovals.requireRead(order, currentUsername);
            User currentUser = userRepository.findByUsername(currentUsername).orElse(null);
            if (currentUser != null && currentUser.getRole() == Role.USER) {
                Customer orderCustomer = order.getCustomer();
                if (orderCustomer.getUser() == null || !orderCustomer.getUser().getId().equals(currentUser.getId())) {
                    throw new AccessDeniedException("Bạn không có quyền xem lịch sử phê duyệt của đơn hàng này.");
                }
            }
        }

        return statusHistory.findByOrderIdOrderByCreatedAtAscIdAsc(orderId).stream()
                .map(h -> OrderApprovalHistoryResponse.builder().id(h.getId()).orderId(orderId)
                        .username(h.getChangedBy()).role("SYSTEM".equals(h.getChangedBy()) ? "SYSTEM" : "USER")
                        .previousStatus(h.getPreviousStatus()).newStatus(h.getNewStatus()).action(h.getReason()).note(h.getReason())
                        .createdAt(java.time.LocalDateTime.ofInstant(h.getCreatedAt(), java.time.ZoneId.of("Asia/Ho_Chi_Minh"))).build()).toList();

    }
}
