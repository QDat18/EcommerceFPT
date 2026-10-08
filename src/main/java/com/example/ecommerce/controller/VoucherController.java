package com.example.ecommerce.controller;

import com.example.ecommerce.entity.Voucher;
import com.example.ecommerce.service.VoucherService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/vouchers")
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService voucherService;

    @PostMapping("/validate")
    public ResponseEntity<ValidateVoucherResponse> validateVoucher(@RequestBody ValidateVoucherRequest request) {
        try {
            Voucher voucher = voucherService.validateVoucher(request.getCode(), request.getOrderTotal());
            BigDecimal discount = voucherService.calculateDiscount(voucher, request.getOrderTotal());
            return ResponseEntity.ok(new ValidateVoucherResponse(true, "Áp dụng mã thành công", discount));
        } catch (RuntimeException ex) {
            return ResponseEntity.ok(new ValidateVoucherResponse(false, ex.getMessage(), BigDecimal.ZERO));
        }
    }

    @Data
    public static class ValidateVoucherRequest {
        private String code;
        private BigDecimal orderTotal;
    }

    @Data
    public static class ValidateVoucherResponse {
        private final boolean valid;
        private final String message;
        private final BigDecimal discountAmount;
    }
}
