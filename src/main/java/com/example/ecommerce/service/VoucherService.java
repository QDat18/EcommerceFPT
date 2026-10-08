package com.example.ecommerce.service;

import com.example.ecommerce.entity.Voucher;
import com.example.ecommerce.exception.DataConstraintException;
import com.example.ecommerce.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class VoucherService {

    private final VoucherRepository voucherRepository;

    @Transactional(readOnly = true)
    public Voucher validateVoucher(String code, BigDecimal orderTotal) {
        if (code == null || code.isBlank()) return null;

        Voucher voucher = voucherRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new DataConstraintException("Mã giảm giá không tồn tại"));

        validateAvailable(voucher);
        return voucher;
    }

    /** Hold the voucher row lock until the surrounding order transaction commits. */
    @Transactional
    public Voucher reserveVoucher(String code, BigDecimal orderTotal) {
        if (code == null || code.isBlank()) return null;
        Voucher voucher = voucherRepository.findForUsage(code)
                .orElseThrow(() -> new DataConstraintException("Mã giảm giá không tồn tại"));
        validateAvailable(voucher);
        voucher.setCurrentUsage(voucher.getCurrentUsage() + 1);
        return voucherRepository.save(voucher);
    }

    private void validateAvailable(Voucher voucher) {

        if (!voucher.getIsActive()) {
            throw new DataConstraintException("Mã giảm giá đã bị vô hiệu hóa");
        }
        if (voucher.getCurrentUsage() >= voucher.getMaxUsage()) {
            throw new DataConstraintException("Mã giảm giá đã hết lượt sử dụng");
        }
        LocalDateTime now = LocalDateTime.now();
        if (voucher.getValidFrom() != null && now.isBefore(voucher.getValidFrom())) {
            throw new DataConstraintException("Mã giảm giá chưa đến thời gian áp dụng");
        }
        if (voucher.getValidTo() != null && now.isAfter(voucher.getValidTo())) {
            throw new DataConstraintException("Mã giảm giá đã hết hạn");
        }

    }

    public BigDecimal calculateDiscount(Voucher voucher, BigDecimal orderTotal) {
        if (voucher == null) return BigDecimal.ZERO;
        
        if (voucher.getDiscountAmount() != null && voucher.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            return voucher.getDiscountAmount();
        } else if (voucher.getDiscountPercentage() != null && voucher.getDiscountPercentage().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal percentage = voucher.getDiscountPercentage().divide(BigDecimal.valueOf(100));
            return orderTotal.multiply(percentage);
        }
        return BigDecimal.ZERO;
    }

}
