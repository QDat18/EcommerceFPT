package com.example.ecommerce.controller;

import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.service.DemoPaymentService;
import com.example.ecommerce.service.VNPayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Thanh toán (Payments)", description = "APIs thanh toán demo và VNPay")
public class PaymentController {
    private final DemoPaymentService demoPaymentService;
    private final VNPayService vnPayService;

    @Operation(summary = "Demo thanh toán", description = "Demo thanh toán cho đơn hàng đang chờ thanh toán (AWAITING_PAYMENT).", security = @SecurityRequirement(name = "bearerAuth"))
    @PostMapping("/orders/{id}/pay")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<OrderResponse> payOrder(
            @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
            @Parameter(description = "Phương thức thanh toán (bank hoặc wallet)", example = "bank") @RequestParam String method,
            Principal principal) {
        String username = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(demoPaymentService.pay(id, username, method));
    }

    @Operation(summary = "Tạo URL thanh toán VNPay", description = "Tạo URL để chuyển hướng người dùng sang VNPay (mặc định điền thông tin thẻ tín dụng/thẻ quốc tế INTCARD hoặc thẻ ATM VNBANK).", security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/orders/{id}/vnpay-url")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Map<String, String>> createVNPayUrl(
            @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
            @Parameter(description = "Mã kênh thanh toán: INTCARD (Thẻ tín dụng/quốc tế), VNBANK (Thẻ nội địa)", example = "INTCARD")
            @RequestParam(required = false, defaultValue = "INTCARD") String bankCode,
            HttpServletRequest request,
            Principal principal) {
        String username = principal != null ? principal.getName() : null;
        String ipAddress = request.getHeader("X-Forwarded-For");
        if (ipAddress == null) ipAddress = request.getRemoteAddr();
        String url = vnPayService.createOrderUrl(id, username, ipAddress, bankCode);
        return ResponseEntity.ok(Map.of("url", url));
    }

    @Operation(summary = "Callback xử lý kết quả trả về từ VNPay", description = "Được gọi tự động sau khi thanh toán xong trên VNPay.")
    @GetMapping("/payment/vnpay-return")
    public ResponseEntity<String> handleVNPayReturn(@RequestParam Map<String, String> params, HttpServletResponse response) throws IOException {
        try {
            vnPayService.handleVNPayReturn(params);
            response.sendRedirect("http://localhost:3000/orders?payment=success");
            return ResponseEntity.ok("Success");
        } catch (Exception e) {
            response.sendRedirect("http://localhost:3000/orders?payment=failed");
            return ResponseEntity.badRequest().body("Failed: " + e.getMessage());
        }
    }
}
