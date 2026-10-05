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
import com.example.ecommerce.service.OrderService;
import com.example.ecommerce.service.OrderNotificationService;
import com.example.ecommerce.service.PurchaseTicketService;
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

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        return createOrder(request, null);
    }

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, String currentUsername) {
        Customer customer;
        User currentUser = null;

        if (StringUtils.hasText(currentUsername)) {
            currentUser = userRepository.findByUsername(currentUsername).orElse(null);
        }

        if (request.getCustomerId() != null) {
            customer = customerRepository.findById(request.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách hàng có ID: " + request.getCustomerId()));

            // Kiểm tra bảo mật: Nếu là tài khoản USER thông thường, không được phép tạo đơn bằng customerId của người khác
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

        Order order = Order.builder()
                .customer(customer)
                .status(OrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemRequest itemReq : request.getItems()) {
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + itemReq.getProductId()));

            if (!"ACTIVE".equalsIgnoreCase(product.getStatus())) {
                throw new DataConstraintException("Sản phẩm '" + product.getName() + "' hiện không được kích hoạt (INACTIVE).");
            }

            if (product.getStock() < itemReq.getQuantity()) {
                throw new DataConstraintException("Sản phẩm '" + product.getName() + "' không đủ số lượng tồn kho. Còn lại: "
                        + product.getStock() + ", Yêu cầu: " + itemReq.getQuantity());
            }

            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));

            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(unitPrice)
                    .subtotal(subtotal)
                    .build();

            order.addOrderItem(orderItem);
            totalAmount = totalAmount.add(subtotal);

            // Trừ tồn kho sản phẩm (Optimistic Locking & Dirty checking)
            product.setStock(product.getStock() - itemReq.getQuantity());
        }

        order.setTotalAmount(totalAmount);
        Order savedOrder = orderRepository.save(order);

        // Tự động khởi tạo Ticket gửi đến Product Owner của sản phẩm trong đơn hàng
        purchaseTicketService.createTicketsForOrder(savedOrder, currentUser, "Khách hàng tạo đơn hàng mới, gửi yêu cầu duyệt tới Product Owner");

        // Ghi lại lịch sử tạo đơn hàng (Audit Log)
        OrderApprovalHistory initialHistory = OrderApprovalHistory.builder()
                .order(savedOrder)
                .user(currentUser)
                .username(currentUser != null ? currentUser.getUsername() : customer.getName())
                .role(currentUser != null ? currentUser.getRole().name() : "USER")
                .previousStatus(null)
                .newStatus(OrderStatus.PENDING)
                .action("CREATE_ORDER")
                .note("Đơn hàng mới được tạo thành công, đã phát hành ticket chờ Product Owner duyệt.")
                .build();
        orderApprovalHistoryRepository.save(initialHistory);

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
        // Kiểm tra phân quyền: Tuyệt đối không cho phép PRODUCT_OWNER cập nhật trực tiếp trạng thái đơn hàng
        User currentUser = null;
        if (StringUtils.hasText(currentUsername)) {
            currentUser = userRepository.findByUsername(currentUsername).orElse(null);
            if (currentUser != null && currentUser.getRole() == Role.PRODUCT_OWNER) {
                throw new AccessDeniedException("Product Owner không được phép cập nhật trực tiếp trạng thái đơn hàng. Bắt buộc phải xử lý thông qua PO Ticket.");
            }
        }

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng có ID: " + id));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getStatus();

        if (order.getPaidAt() != null && newStatus == OrderStatus.CANCELLED) {
            throw new DataConstraintException("Không thể hủy đơn đã thanh toán. Cần quy trình hoàn tiền riêng.");
        }

        // Kiểm tra tính hợp lệ khi chuyển đổi trạng thái (State Machine)
        validateStatusTransition(currentStatus, newStatus);

        // Bắt buộc phải có lý do/ghi chú khi từ chối hoặc trả lại đơn hàng
        if ((newStatus == OrderStatus.REJECTED || newStatus == OrderStatus.RETURNED) && !StringUtils.hasText(request.getNote())) {
            throw new DataConstraintException("Vui lòng cung cấp lý do/ghi chú khi " +
                    (newStatus == OrderStatus.REJECTED ? "từ chối" : "trả lại") + " đơn hàng.");
        }

        // Nếu chuyển sang CANCELLED hoặc REJECTED: hoàn trả lại tồn kho cho từng sản phẩm
        if (newStatus == OrderStatus.CANCELLED || newStatus == OrderStatus.REJECTED) {
            LocalDateTime now = LocalDateTime.now();
            if (order.getItems() != null) {
                for (OrderItem orderItem : order.getItems()) {
                    Product product = orderItem.getProduct();
                    if (product != null) {
                        product.setStock(product.getStock() + orderItem.getQuantity());
                        product.setUpdatedAt(now);
                    }
                }
            }
        }

        order.setStatus(newStatus);
        Order updatedOrder = orderRepository.save(order);
        synchronizeTicketsForAdminOverride(updatedOrder, newStatus, currentUsername);

        String actionName = switch (newStatus) {
            case CONFIRMED -> "APPROVE";
            case REJECTED -> "REJECT";
            case RETURNED -> "RETURN";
            case COMPLETED -> "COMPLETE";
            case CANCELLED -> "CANCEL";
            case PENDING -> "RESUBMIT";
        };

        // Ghi lại lịch sử phê duyệt / chuyển đổi trạng thái
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(updatedOrder)
                .user(currentUser)
                .username(currentUser != null ? currentUser.getUsername() : (currentUsername != null ? currentUsername : "SYSTEM"))
                .role(currentUser != null ? currentUser.getRole().name() : "SYSTEM")
                .previousStatus(currentStatus)
                .newStatus(newStatus)
                .action(actionName)
                .note(StringUtils.hasText(request.getNote()) ? request.getNote() : "Chuyển trạng thái từ " + currentStatus + " sang " + newStatus)
                .build();
        orderApprovalHistoryRepository.save(history);

        orderNotificationService.record(updatedOrder, newStatus, false);

        return orderMapper.toResponse(updatedOrder);
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {
        boolean isValid = switch (current) {
            case PENDING -> next == OrderStatus.CONFIRMED || next == OrderStatus.REJECTED || next == OrderStatus.RETURNED || next == OrderStatus.CANCELLED;
            case RETURNED -> next == OrderStatus.PENDING || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.COMPLETED || next == OrderStatus.CANCELLED;
            case COMPLETED, CANCELLED, REJECTED -> false;
        };
        if (!isValid) {
            throw new DataConstraintException("Không được phép chuyển trạng thái đơn hàng từ " + current + " sang " + next);
        }
    }

    private void synchronizeTicketsForAdminOverride(Order order, OrderStatus newStatus, String username) {
        List<PurchaseTicket> tickets = purchaseTicketRepository.findByOrderId(order.getId());
        for (PurchaseTicket ticket : tickets) {
            switch (newStatus) {
                case CONFIRMED -> {
                    if (ticket.getStatus() == com.example.ecommerce.enums.TicketStatus.PENDING) {
                        ticket.setStatus(com.example.ecommerce.enums.TicketStatus.APPROVED);
                        ticket.setPoNote("Được Admin " + username + " phê duyệt trực tiếp trên đơn hàng.");
                    }
                }
                case RETURNED -> {
                    if (ticket.getStatus() == com.example.ecommerce.enums.TicketStatus.PENDING) {
                        ticket.setStatus(com.example.ecommerce.enums.TicketStatus.RETURNED);
                        ticket.setPoNote("Admin " + username + " trả lại đơn hàng để bổ sung thông tin.");
                    }
                }
                case REJECTED, CANCELLED -> {
                    if (ticket.getStatus() != com.example.ecommerce.enums.TicketStatus.REJECTED
                            && ticket.getStatus() != com.example.ecommerce.enums.TicketStatus.CANCELLED) {
                        ticket.setStatus(newStatus == OrderStatus.REJECTED
                                ? com.example.ecommerce.enums.TicketStatus.REJECTED
                                : com.example.ecommerce.enums.TicketStatus.CANCELLED);
                        ticket.setPoNote("Ticket được đóng bởi Admin " + username + " cùng trạng thái đơn hàng.");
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
        if (status != null) {
            return orderRepository.findByStatus(status, pageable).map(orderMapper::toResponse);
        }
        return orderRepository.findAll(pageable).map(orderMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByCustomerId(Long customerId, OrderStatus status, Pageable pageable) {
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
            return orderRepository.findByCustomerIdAndStatus(customer.getId(), status, pageable).map(orderMapper::toResponse);
        }
        return orderRepository.findByCustomerId(customer.getId(), pageable).map(orderMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderApprovalHistoryResponse> getOrderApprovalHistory(Long orderId, String currentUsername) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng có ID: " + orderId));

        if (StringUtils.hasText(currentUsername)) {
            User currentUser = userRepository.findByUsername(currentUsername).orElse(null);
            if (currentUser != null && currentUser.getRole() == Role.USER) {
                Customer orderCustomer = order.getCustomer();
                if (orderCustomer.getUser() == null || !orderCustomer.getUser().getId().equals(currentUser.getId())) {
                    throw new AccessDeniedException("Bạn không có quyền xem lịch sử phê duyệt của đơn hàng này.");
                }
            }
        }

        List<OrderApprovalHistory> histories = orderApprovalHistoryRepository.findByOrderIdOrderByCreatedAtDesc(orderId);
        return histories.stream()
                .map(h -> OrderApprovalHistoryResponse.builder()
                        .id(h.getId())
                        .orderId(h.getOrder().getId())
                        .username(h.getUsername())
                        .role(h.getRole())
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .action(h.getAction())
                        .note(h.getNote())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }
}
