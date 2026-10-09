package com.example.ecommerce.service;

import com.example.ecommerce.config.VNPayConfig;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.entity.Order;
import com.example.ecommerce.entity.VNPayPaymentAttempt;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.mapper.OrderMapper;
import com.example.ecommerce.repository.OrderRepository;
import com.example.ecommerce.repository.VNPayPaymentAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VNPayService {
    private static final DateTimeFormatter PAYMENT_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));
    private final VNPayConfig vnPayConfig;
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final VNPayPaymentAttemptRepository attempts;
    private final OrderStateTransitionService states;
    private final com.example.ecommerce.repository.PaymentRepository payments;
    private final org.springframework.context.ApplicationEventPublisher events;

    @Transactional
    public String createOrderUrl(Long orderId, String username, String ipAddress) {
        return createOrderUrl(orderId, username, ipAddress, "INTCARD");
    }

    @Transactional
    public String createOrderUrl(Long orderId, String username, String ipAddress, String bankCode) {
        Order order = orderRepository.findForPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        validatePaymentRequest(order, username);

        Instant now = Instant.now();
        var payment=payments.findFirstByOrderIdOrderByIdDesc(orderId).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán."));
        if(!"PENDING".equals(payment.getStatus()) || !now.isBefore(payment.getExpiresAt()))
            throw new DataConstraintException("Giao dịch thanh toán đã hết hạn.");
        if(payment.getAmount().compareTo(order.getTotalAmount())!=0) throw new DataConstraintException("Số tiền giao dịch không khớp.");
        Instant expiry = payment.getExpiresAt();
        order.setPaymentMethod("VNPAY");
        String txnRef = order.getId() + "_" + UUID.randomUUID().toString().replace("-", "");
        long amount = amountMinor(order);
        Map<String, String> params = buildPaymentParameters(order, txnRef, amount, now, expiry, ipAddress, bankCode);
        String payload = canonicalize(params);
        String signature = vnPayConfig.hmacSHA512(vnPayConfig.vnp_HashSecret, payload);
        attempts.save(VNPayPaymentAttempt.builder().order(order).txnRef(txnRef).amountMinor(amount)
                .merchantCode(vnPayConfig.vnp_TmnCode).expiresAt(expiry).createdAt(now).build());
        return vnPayConfig.vnp_PayUrl + "?" + payload + "&vnp_SecureHash=" + signature;
    }

    @Transactional
    public OrderResponse handleVNPayReturn(Map<String, String> params) {
        verifyCallbackSignature(params);

        String txnRef = require(params, "vnp_TxnRef");
        // Lock the order before loading the mutable attempt to avoid a stale callback snapshot.
        Long orderId = attempts.findOrderIdByTxnRef(txnRef)
                .orElseThrow(() -> new DataConstraintException("Giao dịch thanh toán chưa được phát hành"));
        Order order = orderRepository.findForPayment(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đơn hàng"));
        VNPayPaymentAttempt attempt = attempts.findByTxnRef(txnRef)
                .orElseThrow(() -> new DataConstraintException("Không tìm thấy giao dịch thanh toán"));
        String transactionNo = validateCallbackDetails(order, attempt, params);
        if ("SUCCESS".equals(attempt.getStatus())) {
            verifySuccessfulReplay(order, attempt, transactionNo);
            return orderMapper.toResponse(order);
        }
        validatePendingPayment(order, attempt, transactionNo);
        recordSuccessfulPayment(order, attempt, transactionNo);
        return orderMapper.toResponse(order);
    }

    private void validatePaymentRequest(Order order, String username) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        var customerUser = order.getCustomer().getUser();
        if (!isAdmin && (customerUser == null || !customerUser.getUsername().equals(username))) {
            throw new DataConstraintException("Không có quyền thanh toán đơn hàng này");
        }
        if (order.getPaidAt() != null) throw new DataConstraintException("Đơn hàng đã được thanh toán");
        requirePayable(order);
        if(order.getPaymentMethod()!=null && !"VNPAY".equals(order.getPaymentMethod()))
            throw new DataConstraintException("Phương thức thanh toán không khớp lựa chọn của đơn.");
        if (vnPayConfig.vnp_TmnCode == null || vnPayConfig.vnp_TmnCode.isBlank()) {
            throw new IllegalStateException("VNPAY_TMN_CODE must be configured before using VNPay");
        }
    }

    private Map<String, String> buildPaymentParameters(Order order, String txnRef, long amount, Instant now, Instant expiry, String ipAddress, String bankCode) {
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", vnPayConfig.vnp_TmnCode);
        params.put("vnp_Amount", Long.toString(amount));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", "ThanhToanDonHang:" + order.getId());
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", vnPayConfig.vnp_ReturnUrl);
        params.put("vnp_IpAddr", ipAddress == null || ipAddress.isBlank() ? "127.0.0.1" : ipAddress);
        params.put("vnp_CreateDate", PAYMENT_TIME.format(now));
        params.put("vnp_ExpireDate", PAYMENT_TIME.format(expiry));
        if (bankCode != null && !bankCode.isBlank()) params.put("vnp_BankCode", bankCode);
        return params;
    }

    private void verifyCallbackSignature(Map<String, String> params) {
        String secureHash = require(params, "vnp_SecureHash");
        String calculated = vnPayConfig.hmacSHA512(vnPayConfig.vnp_HashSecret, canonicalize(params));
        if (!MessageDigest.isEqual(calculated.getBytes(StandardCharsets.US_ASCII),
                secureHash.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII))) {
            throw new DataConstraintException("Chữ ký không hợp lệ");
        }
    }

    private String validateCallbackDetails(Order order, VNPayPaymentAttempt attempt, Map<String, String> params) {
        if (!attempt.getMerchantCode().equals(require(params, "vnp_TmnCode"))
                || !attempt.getMerchantCode().equals(vnPayConfig.vnp_TmnCode)) {
            throw new DataConstraintException("Mã merchant không khớp giao dịch");
        }
        long receivedAmount;
        try {
            receivedAmount = Long.parseLong(require(params, "vnp_Amount"));
        } catch (NumberFormatException ex) {
            throw new DataConstraintException("Số tiền thanh toán không hợp lệ");
        }
        if (receivedAmount != attempt.getAmountMinor() || receivedAmount != amountMinor(order)) {
            throw new DataConstraintException("Số tiền thanh toán không khớp đơn hàng");
        }
        if (!"00".equals(require(params, "vnp_ResponseCode"))
                || !"00".equals(require(params, "vnp_TransactionStatus"))) {
            throw new DataConstraintException("Thanh toán thất bại");
        }
        String transactionNo = require(params, "vnp_TransactionNo");
        if (!transactionNo.matches("[0-9]{1,100}") || transactionNo.chars().allMatch(c -> c == '0')) {
            throw new DataConstraintException("Mã giao dịch VNPay không hợp lệ");
        }
        return transactionNo;
    }

    private void verifySuccessfulReplay(Order order, VNPayPaymentAttempt attempt, String transactionNo) {
        if (transactionNo.equals(attempt.getTransactionNo()) && order.getPaidAt() != null
                && "VNPAY".equals(order.getPaymentMethod())
                && transactionNo.equals(order.getPaymentReference())
                && (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.CONFIRMED || order.getStatus() == OrderStatus.COMPLETED)) {
            return;
        }
        throw new DataConstraintException("Giao dịch đã xử lý có kết quả không khớp");
    }

    private void validatePendingPayment(Order order, VNPayPaymentAttempt attempt, String transactionNo) {
        if (!"PENDING".equals(attempt.getStatus())) {
            throw new DataConstraintException("Giao dịch không còn chờ thanh toán");
        }
        if (order.getPaidAt() != null) throw new DataConstraintException("Đơn hàng đã được thanh toán bằng giao dịch khác");
        requirePayable(order);
        if(order.getPaymentMethod()!=null && !"VNPAY".equals(order.getPaymentMethod()))
            throw new DataConstraintException("Đơn sử dụng phương thức thanh toán khác.");
        var payment=payments.findFirstByOrderIdOrderByIdDesc(order.getId()).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán."));
        if(!"PENDING".equals(payment.getStatus()) || !Instant.now().isBefore(payment.getExpiresAt()))
            throw new DataConstraintException("Giao dịch thanh toán đã hết hạn.");
        if(payment.getAmount().compareTo(order.getTotalAmount())!=0) throw new DataConstraintException("Số tiền giao dịch không khớp.");
        if (!Instant.now().isBefore(attempt.getExpiresAt())) {
            throw new DataConstraintException("Giao dịch thanh toán đã hết hạn, cần đối soát nếu đã thu tiền");
        }
        if (attempts.existsByTransactionNo(transactionNo)) {
            throw new DataConstraintException("Mã giao dịch VNPay đã được dùng");
        }
    }

    private void recordSuccessfulPayment(Order order, VNPayPaymentAttempt attempt, String transactionNo) {
        payments.findFirstByOrderIdOrderByIdDesc(order.getId()).orElseThrow().setStatus("SUCCESS");
        attempt.setStatus("SUCCESS");
        attempt.setTransactionNo(transactionNo);
        order.setPaidAt(LocalDateTime.ofInstant(java.time.Instant.now(), java.time.ZoneOffset.UTC));
        states.transition(order, OrderStatus.PAID, "PAYMENT_SUCCESS", "PAYMENT_GATEWAY");
        events.publishEvent(new PaymentService.OrderPaidEvent(order.getId()));
        order.setPaymentMethod("VNPAY");
        order.setPaymentReference(transactionNo);
        attempts.save(attempt);
        orderRepository.saveAndFlush(order);
    }

    private void requirePayable(Order order) {
        if (order.getStatus() != OrderStatus.AWAITING_PAYMENT) {
            throw new DataConstraintException("Chỉ thanh toán được sau khi checkout");
        }
    }

    private long amountMinor(Order order) {
        try {
            long value = order.getTotalAmount().movePointRight(2).longValueExact();
            if (value <= 0) throw new ArithmeticException("Nonpositive amount");
            return value;
        } catch (ArithmeticException ex) {
            throw new DataConstraintException("Số tiền đơn hàng không thể thanh toán qua VNPay");
        }
    }

    private String require(Map<String, String> params, String name) {
        String value = params.get(name);
        if (value == null || value.isBlank()) throw new DataConstraintException("Thiếu tham số thanh toán: " + name);
        return value;
    }

    // VNPay 2.1.0 Java reference: sorted fields, URL-encoded values (+ for spaces).
    private String canonicalize(Map<String, String> params) {
        return new TreeMap<>(params).entrySet().stream()
                .filter(e -> e.getKey().startsWith("vnp_") && !e.getKey().equals("vnp_SecureHash")
                        && !e.getKey().equals("vnp_SecureHashType") && e.getValue() != null && !e.getValue().isEmpty())
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
                .collect(Collectors.joining("&"));
    }
}
