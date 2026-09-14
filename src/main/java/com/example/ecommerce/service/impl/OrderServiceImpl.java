package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.request.order.CreateOrderRequest;
import com.example.ecommerce.dto.request.order.OrderItemRequest;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.OrderItem;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final OrderMapper orderMapper;

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        // check customer ton tai va dang active
        Customer customer = customerRepository.findById(request.getCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException("Khong tim thay khach hang co ID: " + request.getCustomerId()));

        if ("INACTIVE".equalsIgnoreCase(customer.getStatus())) {
            throw new DataConstraintException("Khach hang nay da bi vo hieu hoa (INACTIVE), khong the tao don hang.");
        }

        Order order = Order.builder()
                .customer(customer)
                .status(OrderStatus.PENDING)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemRequest itemReq : request.getItems()) {
            // check product ton tai
            Product product = productRepository.findById(itemReq.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Khong tim thay san pham co ID: " + itemReq.getProductId()));

            // kiem tra product active khong
            if (!"ACTIVE".equalsIgnoreCase(product.getStatus())) {
                throw new DataConstraintException("San pham '" + product.getName() + "' hien khong duoc kich hoat (INACTIVE).");
            }

            // kiem tra so luong ton kho
            if (product.getStock() < itemReq.getQuantity()) {
                throw new DataConstraintException("San pham '" + product.getName() + "' khong du so luong ton kho. Con lai: "
                        + product.getStock() + ", Yeu cau: " + itemReq.getQuantity());
            }

            // Luu unitPrice tai thoi diem mua tinh subtotal
            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            
            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(itemReq.getQuantity())
                    .unitPrice(unitPrice)
                    .subtotal(subtotal)
                    .build();

            // Dung helper method thiet lap quan he 2 chieu
            order.addOrderItem(orderItem);

            // Cong vao total amount
            totalAmount = totalAmount.add(subtotal);

            // Tru stock cua product (Dirty Checking se tu dong sync xuong DB trong Transaction)
            product.setStock(product.getStock() - itemReq.getQuantity());
        }

        order.setTotalAmount(totalAmount);

        // Luu vao DB (CascadeType.ALL se tu dong luu luon cac OrderItem)\
        Order savedOrder = orderRepository.save(order);
        return orderMapper.toResponse(savedOrder);
    }

    @Override
    @Transactional
    public OrderResponse updateOrderStatus(Long id, OrderStatus newStatus) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Khong tim thay don hang co ID: " + id));
        OrderStatus currentStatus = order.getStatus();
        // Kiem tra tinh hop le khi chuyen doi trang thai
        validateStatusTransition(currentStatus, newStatus);

        // Neu chuyen sang CANCELLED thi hoan tra lai ton kho cho tung san pham
        if (newStatus == OrderStatus.CANCELLED) {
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
        return orderMapper.toResponse(updatedOrder);
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {
        boolean isValid = switch (current) {
            case PENDING -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!isValid) {
            throw new DataConstraintException("Khong duoc quyen chuyen trang thai don hang tu " + current + " sang " + next);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Khong tim thay don hang co ID: " + id));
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
}
