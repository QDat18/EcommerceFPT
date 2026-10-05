package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.order.ResubmitTicketRequest;
import com.example.ecommerce.dto.request.order.TicketDecisionRequest;
import com.example.ecommerce.dto.response.PurchaseTicketResponse;
import com.example.ecommerce.entity.*;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.enums.TicketStatus;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.OrderApprovalHistoryRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.PurchaseTicketRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.PurchaseTicketService;
import com.example.ecommerce.service.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PurchaseTicketServiceImpl implements PurchaseTicketService {

    private final PurchaseTicketRepository purchaseTicketRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final OrderApprovalHistoryRepository orderApprovalHistoryRepository;
    private final OrderMapper orderMapper;
    private final OrderNotificationService orderNotificationService;

    @Override
    @Transactional
    public List<PurchaseTicketResponse> createTicketsForOrder(Order order, User currentUser, String userNote) {
        Set<User> owners = new HashSet<>();
        if (order.getItems() != null) {
            for (OrderItem item : order.getItems()) {
                Product product = item.getProduct();
                if (product != null && product.getOwner() != null) {
                    owners.add(product.getOwner());
                }
            }
        }

        // Nếu sản phẩm chưa gán PO cụ thể, tìm PO mặc định hoặc để null cho Admin xử lý
        if (owners.isEmpty()) {
            owners.add(null);
        }

        List<PurchaseTicket> createdTickets = new ArrayList<>();
        int count = 1;
        for (User po : owners) {
            String ticketCode = "TCK-" + order.getId() + "-" + System.currentTimeMillis() % 100000 + "-" + count++;
            PurchaseTicket ticket = PurchaseTicket.builder()
                    .ticketCode(ticketCode)
                    .order(order)
                    .productOwner(po)
                    .customer(order.getCustomer())
                    .status(TicketStatus.PENDING)
                    .userNote(userNote)
                    .build();
            createdTickets.add(purchaseTicketRepository.save(ticket));
        }

        return createdTickets.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PurchaseTicketResponse> getTicketsForPO(TicketStatus status, Pageable pageable, String poUsername) {
        User po = userRepository.findByUsername(poUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản: " + poUsername));

        Page<PurchaseTicket> ticketsPage;
        if (po.getRole() == Role.ADMIN) {
            // Admin có thể xem toàn bộ ticket
            ticketsPage = status != null ?
                    purchaseTicketRepository.findByStatus(status, pageable) :
                    purchaseTicketRepository.findAll(pageable);
        } else {
            // PO chỉ xem ticket của chính mình
            ticketsPage = status != null ?
                    purchaseTicketRepository.findByProductOwnerIdAndStatus(po.getId(), status, pageable) :
                    purchaseTicketRepository.findByProductOwnerId(po.getId(), pageable);
        }

        return ticketsPage.map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public PurchaseTicketResponse getTicketById(Long ticketId, String currentUsername) {
        PurchaseTicket ticket = purchaseTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ticket có ID: " + ticketId));

        validateViewPermission(ticket, currentUsername);
        return toResponse(ticket);
    }

    @Override
    @Transactional
    public PurchaseTicketResponse approveTicket(Long ticketId, TicketDecisionRequest request, String poUsername) {
        PurchaseTicket ticket = purchaseTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ticket có ID: " + ticketId));

        validatePoActionPermission(ticket, poUsername);

        Order order = ticket.getOrder();
        validateOrderCanBeDecided(order);

        if (ticket.getStatus() != TicketStatus.PENDING) {
            throw new DataConstraintException("Chỉ có thể phê duyệt ticket khi đang ở trạng thái PENDING. Trạng thái hiện tại: " + ticket.getStatus());
        }

        ticket.setStatus(TicketStatus.APPROVED);
        ticket.setPoNote(request != null ? request.getNote() : null);
        PurchaseTicket savedTicket = purchaseTicketRepository.save(ticket);

        // Kiểm tra Order: Nếu tất cả các ticket của đơn hàng đều đã APPROVED -> Chuyển đơn sang CONFIRMED
        List<PurchaseTicket> allTickets = purchaseTicketRepository.findByOrderId(order.getId());
        boolean allApproved = allTickets.stream().allMatch(t -> t.getStatus() == TicketStatus.APPROVED);
        if (allApproved) {
            order.setStatus(OrderStatus.CONFIRMED);
            orderRepository.save(order);
            orderNotificationService.record(order, OrderStatus.CONFIRMED, false);
        }

        // Ghi lại lịch sử phê duyệt
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(order)
                .username(poUsername)
                .role(Role.PRODUCT_OWNER.name())
                .previousStatus(order.getStatus() == OrderStatus.CONFIRMED ? OrderStatus.PENDING : order.getStatus())
                .newStatus(allApproved ? OrderStatus.CONFIRMED : OrderStatus.PENDING)
                .action("PO_APPROVE_TICKET")
                .note("Product Owner (" + poUsername + ") đã phê duyệt ticket: " + ticket.getTicketCode() +
                        (StringUtils.hasText(ticket.getPoNote()) ? " | Ghi chú: " + ticket.getPoNote() : ""))
                .build();
        orderApprovalHistoryRepository.save(history);

        return toResponse(savedTicket);
    }

    @Override
    @Transactional
    public PurchaseTicketResponse rejectTicket(Long ticketId, TicketDecisionRequest request, String poUsername) {
        PurchaseTicket ticket = purchaseTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ticket có ID: " + ticketId));

        validatePoActionPermission(ticket, poUsername);

        Order order = ticket.getOrder();
        validateOrderCanBeDecided(order);

        if (request == null || !StringUtils.hasText(request.getNote())) {
            throw new DataConstraintException("Bắt buộc phải nhập lý do khi từ chối phê duyệt ticket.");
        }

        if (ticket.getStatus() != TicketStatus.PENDING) {
            throw new DataConstraintException("Chỉ có thể từ chối ticket khi đang ở trạng thái PENDING. Trạng thái hiện tại: " + ticket.getStatus());
        }

        ticket.setStatus(TicketStatus.REJECTED);
        ticket.setPoNote(request.getNote());
        PurchaseTicket savedTicket = purchaseTicketRepository.save(ticket);

        // Một ticket bị từ chối làm toàn bộ đơn kết thúc. Hoàn toàn bộ phần giữ kho đúng một lần.
        OrderStatus prevStatus = order.getStatus();
        order.setStatus(OrderStatus.REJECTED);
        orderRepository.save(order);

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

        // Đóng các ticket còn lại để không thể tiếp tục duyệt trên một đơn đã bị từ chối.
        for (PurchaseTicket relatedTicket : purchaseTicketRepository.findByOrderId(order.getId())) {
            if (!relatedTicket.getId().equals(ticket.getId())
                    && relatedTicket.getStatus() != TicketStatus.REJECTED
                    && relatedTicket.getStatus() != TicketStatus.CANCELLED) {
                relatedTicket.setStatus(TicketStatus.CANCELLED);
                relatedTicket.setPoNote("Ticket được đóng tự động vì một Product Owner đã từ chối đơn hàng.");
                purchaseTicketRepository.save(relatedTicket);
            }
        }

        // Ghi lại lịch sử từ chối
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(order)
                .username(poUsername)
                .role(Role.PRODUCT_OWNER.name())
                .previousStatus(prevStatus)
                .newStatus(OrderStatus.REJECTED)
                .action("PO_REJECT_TICKET")
                .note("Product Owner (" + poUsername + ") đã từ chối ticket: " + ticket.getTicketCode() + " | Lý do: " + request.getNote())
                .build();
        orderApprovalHistoryRepository.save(history);

        if (prevStatus != OrderStatus.REJECTED) {
            orderNotificationService.record(order, OrderStatus.REJECTED, false);
        }

        return toResponse(savedTicket);
    }

    @Override
    @Transactional
    public PurchaseTicketResponse returnTicket(Long ticketId, TicketDecisionRequest request, String poUsername) {
        PurchaseTicket ticket = purchaseTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ticket có ID: " + ticketId));

        validatePoActionPermission(ticket, poUsername);

        Order order = ticket.getOrder();
        validateOrderCanBeDecided(order);

        if (request == null || !StringUtils.hasText(request.getNote())) {
            throw new DataConstraintException("Bắt buộc phải nhập lý do/hướng dẫn sửa đổi khi trả lại ticket.");
        }

        if (ticket.getStatus() != TicketStatus.PENDING) {
            throw new DataConstraintException("Chỉ có thể trả lại ticket khi đang ở trạng thái PENDING. Trạng thái hiện tại: " + ticket.getStatus());
        }

        ticket.setStatus(TicketStatus.RETURNED);
        ticket.setPoNote(request.getNote());
        PurchaseTicket savedTicket = purchaseTicketRepository.save(ticket);

        // Chuyển trạng thái đơn hàng sang RETURNED
        OrderStatus prevStatus = order.getStatus();
        order.setStatus(OrderStatus.RETURNED);
        orderRepository.save(order);

        // Ghi lại lịch sử trả lại
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(order)
                .username(poUsername)
                .role(Role.PRODUCT_OWNER.name())
                .previousStatus(prevStatus)
                .newStatus(OrderStatus.RETURNED)
                .action("PO_RETURN_TICKET")
                .note("Product Owner (" + poUsername + ") đã trả lại phiếu yêu cầu sửa đổi. Hướng dẫn: " + request.getNote())
                .build();
        orderApprovalHistoryRepository.save(history);

        return toResponse(savedTicket);
    }

    @Override
    @Transactional
    public PurchaseTicketResponse resubmitTicket(Long ticketId, ResubmitTicketRequest request, String userUsername) {
        PurchaseTicket ticket = purchaseTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ticket có ID: " + ticketId));

        Customer customer = ticket.getCustomer();
        if (customer.getUser() == null || !customer.getUser().getUsername().equals(userUsername)) {
            throw new AccessDeniedException("Bạn không có quyền nộp lại ticket của khách hàng khác.");
        }

        if (ticket.getStatus() != TicketStatus.RETURNED) {
            throw new DataConstraintException("Chỉ có thể nộp lại ticket khi đang ở trạng thái RETURNED. Trạng thái hiện tại: " + ticket.getStatus());
        }

        // Chặn resubmit nếu đơn hàng đã bị REJECTED hoặc CANCELLED
        Order order = ticket.getOrder();
        if (order.getStatus() == OrderStatus.REJECTED || order.getStatus() == OrderStatus.CANCELLED) {
            throw new DataConstraintException("Không thể nộp lại ticket khi đơn hàng đã ở trạng thái " + order.getStatus());
        }

        ticket.setStatus(TicketStatus.PENDING);
        ticket.setUserNote(request.getUserNote());
        PurchaseTicket savedTicket = purchaseTicketRepository.save(ticket);

        // Tính lại trạng thái từ toàn bộ ticket, không ghi đè RETURNED của PO khác.
        boolean stillHasReturnedTicket = purchaseTicketRepository.findByOrderId(order.getId()).stream()
                .anyMatch(t -> t.getStatus() == TicketStatus.RETURNED);
        order.setStatus(stillHasReturnedTicket ? OrderStatus.RETURNED : OrderStatus.PENDING);
        orderRepository.save(order);

        // Ghi lại lịch sử khách hàng nộp lại
        OrderApprovalHistory history = OrderApprovalHistory.builder()
                .order(order)
                .username(userUsername)
                .role(Role.USER.name())
                .previousStatus(OrderStatus.RETURNED)
                .newStatus(order.getStatus())
                .action("USER_RESUBMIT_TICKET")
                .note("Khách hàng đã nộp lại phiếu sau khi sửa đổi. Nội dung giải trình: " + request.getUserNote())
                .build();
        orderApprovalHistoryRepository.save(history);

        return toResponse(savedTicket);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseTicketResponse> getTicketsByOrderId(Long orderId, String currentUsername) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng có ID: " + orderId));

        List<PurchaseTicket> tickets = purchaseTicketRepository.findByOrderId(orderId);
        User user = userRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng: " + currentUsername));
        if (user.getRole() == Role.USER) {
            Customer customer = order.getCustomer();
            if (customer.getUser() == null || !customer.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("Bạn không có quyền xem ticket của đơn hàng này.");
            }
        }
        if (user.getRole() == Role.PRODUCT_OWNER) {
            tickets = tickets.stream()
                    .filter(t -> t.getProductOwner() != null && t.getProductOwner().getId().equals(user.getId()))
                    .toList();
        }
        return tickets.stream().map(this::toResponse).toList();
    }

    private void validatePoActionPermission(PurchaseTicket ticket, String poUsername) {
        User user = userRepository.findByUsername(poUsername)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng: " + poUsername));

        if (user.getRole() == Role.ADMIN) {
            return;
        }

        if (user.getRole() != Role.PRODUCT_OWNER || ticket.getProductOwner() == null
                || !ticket.getProductOwner().getId().equals(user.getId())) {
            throw new AccessDeniedException("Bạn không phải là Product Owner được phân công cho ticket này.");
        }
    }

    private void validateViewPermission(PurchaseTicket ticket, String username) {
        if (!StringUtils.hasText(username)) {
            return;
        }
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || user.getRole() == Role.ADMIN) {
            return;
        }

        if (user.getRole() == Role.PRODUCT_OWNER) {
            if (ticket.getProductOwner() == null || !ticket.getProductOwner().getId().equals(user.getId())) {
                throw new AccessDeniedException("Bạn không có quyền xem ticket của Product Owner khác.");
            }
        } else if (user.getRole() == Role.USER) {
            Customer customer = ticket.getCustomer();
            if (customer.getUser() == null || !customer.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("Bạn không có quyền xem ticket của đơn hàng này.");
            }
        }
    }

    private void validateOrderCanBeDecided(Order order) {
        if (order == null || order.getStatus() != OrderStatus.PENDING) {
            throw new DataConstraintException("Chỉ có thể xử lý ticket khi đơn hàng đang ở trạng thái PENDING. Trạng thái hiện tại: "
                    + (order != null ? order.getStatus() : "UNKNOWN"));
        }
    }

    private PurchaseTicketResponse toResponse(PurchaseTicket ticket) {
        return PurchaseTicketResponse.builder()
                .id(ticket.getId())
                .ticketCode(ticket.getTicketCode())
                .orderId(ticket.getOrder() != null ? ticket.getOrder().getId() : null)
                .customerId(ticket.getCustomer() != null ? ticket.getCustomer().getId() : null)
                .customerName(ticket.getCustomer() != null ? ticket.getCustomer().getName() : null)
                .customerEmail(ticket.getCustomer() != null ? ticket.getCustomer().getEmail() : null)
                .productOwnerId(ticket.getProductOwner() != null ? ticket.getProductOwner().getId() : null)
                .productOwnerUsername(ticket.getProductOwner() != null ? ticket.getProductOwner().getUsername() : null)
                .status(ticket.getStatus())
                .poNote(ticket.getPoNote())
                .userNote(ticket.getUserNote())
                .order(ticket.getOrder() != null ? orderMapper.toResponse(ticket.getOrder()) : null)
                .createdAt(ticket.getCreatedAt())
                .updatedAt(ticket.getUpdatedAt())
                .build();
    }
}
