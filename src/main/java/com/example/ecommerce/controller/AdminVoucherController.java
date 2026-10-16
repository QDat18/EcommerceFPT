package com.example.ecommerce.controller;

import com.example.ecommerce.entity.Voucher;
import com.example.ecommerce.exception.DuplicateResourceException;
import com.example.ecommerce.exception.FieldValidationException;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.VoucherRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/vouchers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Quản trị voucher (Admin Vouchers)", description = "ADMIN quản lý mã giảm giá, thời hạn áp dụng và giới hạn lượt sử dụng.")
public class AdminVoucherController {

    private final VoucherRepository voucherRepository;

    @Operation(summary = "Danh sách voucher có phân trang", description = """
            Chỉ ADMIN được truy cập. Trả Page<Voucher> gồm code, giá trị giảm cố định hoặc phần trăm,
            maxUsage, currentUsage, validFrom, validTo, isActive, version và createdAt.
            Không tự lọc voucher còn hiệu lực: danh sách gồm cả mã inactive, hết hạn hoặc đã hết lượt.
            Phân trang bằng page (bắt đầu 0), size (mặc định 20), sort, ví dụ sort=createdAt,desc.
            API hiện không hỗ trợ tìm theo code hoặc lọc isActive qua query.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trang voucher và tổng số bản ghi"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN")
    })
    @GetMapping
    public Page<Voucher> getVouchers(@ParameterObject Pageable pageable) {
        return voucherRepository.findAll(pageable);
    }

    @Operation(summary = "Tạo voucher mới", description = """
            Chỉ ADMIN được truy cập. Gửi JSON gồm code, discountAmount, discountPercentage,
            maxUsage, validFrom, validTo và isActive. Khi tạo mới không gửi id, version hoặc createdAt;
            currentUsage nên để mặc định 0. Entity mặc định maxUsage=100 và isActive=true nếu bỏ qua các trường này.
            Code bắt buộc, duy nhất và tối đa 50 ký tự theo ràng buộc DB.
            Khi áp dụng vào đơn, discountAmount dương được ưu tiên trước discountPercentage;
            không cộng cả hai loại giảm giá. Nếu giảm vượt subtotal, total đơn được giữ tối thiểu bằng 0.
            ValidFrom/validTo là LocalDateTime, ví dụ 2026-10-08T09:00:00; null nghĩa không giới hạn đầu/cuối.
            API quản trị hiện lưu entity trực tiếp, chưa có DTO validation để kiểm khoảng ngày,
            số lượt hoặc khoảng phần trăm. Trả voucher đã lưu với HTTP 200, không phải 201.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Voucher đã lưu",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = Voucher.class))),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "500", description = "Vi phạm ràng buộc DB, ví dụ code trùng/null; lỗi hiện chưa được chuẩn hóa thành 400/409")
    })
    @PostMapping
    public Voucher createVoucher(@RequestBody Voucher voucher) {
        voucher.setId(null);
        voucher.setVersion(0);
        if (voucher.getCurrentUsage() == null) {
            voucher.setCurrentUsage(0);
        }
        if (voucher.getMaxUsage() == null) {
            voucher.setMaxUsage(100);
        }
        if (voucher.getIsActive() == null) {
            voucher.setIsActive(true);
        }
        if (voucher.getCode() == null || voucher.getCode().trim().isEmpty()) {
            throw new FieldValidationException("VALIDATION_ERROR", "code", "Mã voucher không được để trống.");
        }
        voucher.setCode(voucher.getCode().trim().toUpperCase());
        if (voucherRepository.findByCodeIgnoreCase(voucher.getCode()).isPresent()) {
            throw new DuplicateResourceException("VOUCHER_CODE_EXISTS", Map.of("code", "Mã voucher đã tồn tại: " + voucher.getCode()));
        }
        return voucherRepository.save(voucher);
    }

    @Operation(summary = "Cập nhật cấu hình voucher", description = """
            Chỉ ADMIN được truy cập. ID trên đường dẫn xác định voucher cần sửa.
            Cập nhật code, discountAmount, discountPercentage, maxUsage, validFrom, validTo và isActive;
            giữ nguyên id, currentUsage và createdAt. Version do JPA quản lý, không gán từ request.
            Gửi đầy đủ các trường cấu hình muốn giữ: đây là PUT, các trường optional null có thể xóa giá trị cũ.
            Bỏ qua maxUsage/isActive trong body dùng mặc định entity 100/true, không giữ giá trị cũ.
            Việc sửa không tiêu thêm lượt và không tính lại giảm giá của đơn đã tạo ngay tại API này.
            Khi tạo đơn, voucher chỉ dùng được nếu active, còn lượt và trong thời hạn; giảm cố định được ưu tiên.
            Nếu ID không tồn tại, controller hiện dùng orElseThrow() và trả lỗi 500, chưa chuẩn hóa thành 404.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Voucher sau cập nhật"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION: voucher vừa được giao dịch khác cập nhật"),
            @ApiResponse(responseCode = "500", description = "ID không tồn tại hoặc vi phạm ràng buộc DB chưa được chuẩn hóa")
    })
    @PutMapping("/{id}")
    public Voucher updateVoucher(
            @Parameter(description = "ID voucher cần cập nhật", example = "1") @PathVariable Long id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Cấu hình voucher; không dùng currentUsage trong request để sửa lượt đã tiêu",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = Voucher.class),
                            examples = @ExampleObject(value = """
                                    {"code":"WELCOME10","discountAmount":0,"discountPercentage":10,"maxUsage":100,
                                     "validFrom":"2026-10-08T00:00:00","validTo":"2026-10-31T23:59:59","isActive":true}
                                    """)))
            @RequestBody Voucher voucherDetails) {
        Voucher voucher = voucherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy voucher: " + id));
        if (voucherDetails.getCode() == null || voucherDetails.getCode().trim().isEmpty()) {
            throw new FieldValidationException("VALIDATION_ERROR", "code", "Mã voucher không được để trống.");
        }
        String newCode = voucherDetails.getCode().trim().toUpperCase();
        voucherRepository.findByCodeIgnoreCase(newCode).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new DuplicateResourceException("VOUCHER_CODE_EXISTS", Map.of("code", "Mã voucher đã tồn tại: " + newCode));
            }
        });
        voucher.setCode(newCode);
        voucher.setDiscountAmount(voucherDetails.getDiscountAmount());
        voucher.setDiscountPercentage(voucherDetails.getDiscountPercentage());
        voucher.setMaxUsage(voucherDetails.getMaxUsage() != null ? voucherDetails.getMaxUsage() : 100);
        voucher.setValidFrom(voucherDetails.getValidFrom());
        voucher.setValidTo(voucherDetails.getValidTo());
        voucher.setIsActive(voucherDetails.getIsActive() != null ? voucherDetails.getIsActive() : true);
        return voucherRepository.save(voucher);
    }

    @Operation(summary = "Xóa voucher khỏi hệ thống", description = """
            Chỉ ADMIN được truy cập. Xóa hẳn bản ghi voucher theo ID, không phải chuyển isActive=false.
            Không yêu cầu body; thành công trả HTTP 204 không body.
            Controller không kiểm currentUsage hoặc các đơn đã áp dụng mã trước khi xóa.
            Các đơn cũ giữ voucherCode và discountAmount đã ghi, không tự tính lại hoặc hoàn lượt khi xóa.
            Đơn PENDING có voucherCode này có thể không sửa item được vì lúc tính lại discount cần tìm voucher.
            Nếu chỉ muốn ngừng áp dụng cho đơn mới và giữ cấu hình, dùng PUT với isActive=false.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Hoàn tất yêu cầu xóa, không có response body", content = @Content),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVoucher(
            @Parameter(description = "ID voucher cần xóa hẳn", example = "1") @PathVariable Long id) {
        if (!voucherRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy voucher: " + id);
        }
        voucherRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
