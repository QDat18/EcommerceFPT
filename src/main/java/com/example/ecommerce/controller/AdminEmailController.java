package com.example.ecommerce.controller;

import com.example.ecommerce.service.EmailOutboxStore;
import com.example.ecommerce.service.EmailOutboxStore.AdminEmailDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/emails")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Quản trị email (Admin Emails)", description = "ADMIN theo dõi email outbox, sửa người nhận, gửi lại email thất bại và tạo email kiểm tra SMTP.")
public class AdminEmailController {

    private final EmailOutboxStore emailOutboxStore;

    @Operation(summary = "Danh sách email trong outbox", description = """
            Chỉ ADMIN được truy cập. Trả array AdminEmailDto, sắp xếp createdAt giảm dần;
            không phải Page và không có totalElements/totalPages. Các trường gồm id, eventKey,
            recipient, subject, status, attempts, nextAttemptAt, sentAt, lastError, createdAt;
            không trả body HTML, template hoặc referenceId.
            Status là bộ lọc chính xác: PENDING, PROCESSING, SENT, FAILED hoặc CANCELLED;
            bỏ trống thì lấy mọi trạng thái. Attempts đếm số lần gửi lỗi; lần lỗi thứ 5 chuyển FAILED.
            Page bắt đầu 0, size mặc định 20 và được giới hạn 1..100; page âm được dùng như 0.
            Hỗ trợ limit/offset cũ: limit nếu có thay size của số dòng trả về; offset nếu có thay offset tính từ page*size.
            Khi dùng limit mà không có offset, offset vẫn tính theo page*size, không theo page*limit.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Array email thỏa bộ lọc, có thể rỗng"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc access token không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN")
    })
    @GetMapping
    public ResponseEntity<List<AdminEmailDto>> listEmails(
            @Parameter(description = "Trạng thái email so sánh chính xác; bỏ trống để lấy tất cả", example = "FAILED")
            @RequestParam(required = false) String status,
            @Parameter(description = "Trang bắt đầu từ 0", example = "0") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Số dòng mỗi trang; giới hạn 1..100", example = "20") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Tham số cũ thay số dòng trả về, giới hạn 1..100; không thay page*size", example = "20")
            @RequestParam(required = false) Integer limit,
            @Parameter(description = "Tham số cũ thay offset phân trang; giá trị âm dùng như 0", example = "0")
            @RequestParam(required = false) Integer offset) {
        List<AdminEmailDto> emails = emailOutboxStore.listAdminEmails(status, limit != null ? Math.max(1, Math.min(limit, 100)) : Math.max(1, Math.min(size, 100)),
                offset != null ? Math.max(0, offset) : Math.multiplyExact(Math.max(0, page), Math.max(1, Math.min(size, 100))));
        return ResponseEntity.ok(emails);
    }

    @Operation(summary = "Thống kê số lượng email theo trạng thái", description = "Trả về số lượng email nhóm theo status (FAILED, PENDING, SENT, CANCELLED)")
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> getEmailStats() {
        return ResponseEntity.ok(emailOutboxStore.countEmailStats());
    }


    @Operation(summary = "Thử gửi lại email thất bại (Retry)", description = """
            Chỉ ADMIN được truy cập. Đưa email đang ở trạng thái FAILED trở lại hàng đợi PENDING để worker thử gửi lại.
            Không yêu cầu request body.
            Khi thực hiện thành công:
            - Chuyển trạng thái email từ FAILED về PENDING.
            - Đặt lại số lần thử gửi (attempts = 0) và thời gian thử gửi kế tiếp (nextAttemptAt) về thời điểm hiện tại.
            - Xóa lỗi cũ (lastError) và giải phóng khóa claim (claim_token, claim_until).
            - Giữ nguyên thông tin người nhận (recipient), tiêu đề (subject) và nội dung (body) của email.
            Lưu ý:
            - Trả về 200 xác nhận đã đưa email vào hàng đợi; tiến trình nền (worker) sẽ gửi email khi MAIL_ENABLED=true.
            - Nếu email không ở trạng thái FAILED (ví dụ PENDING, PROCESSING, SENT, CANCELLED), trả về lỗi 409 EMAIL_NOT_RESENDABLE.
            - Nếu không tìm thấy email theo ID, trả về lỗi 404.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đã đưa email trở lại hàng đợi PENDING thành công"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy email"),
            @ApiResponse(responseCode = "409", description = "EMAIL_NOT_RESENDABLE: chỉ email FAILED mới được thử gửi lại")
    })
    @PostMapping("/{id}/retry")
    public ResponseEntity<Map<String, String>> forceRetry(
            @Parameter(description = "ID email outbox đang ở trạng thái FAILED", example = "1") @PathVariable long id) {
        emailOutboxStore.forceRetry(id);
        return ResponseEntity.ok(Map.of("message", "Email has been put back to PENDING queue for retry."));
    }

    @Operation(summary = "Gửi lại email thất bại vào hàng đợi (Resend)", description = """
            Chỉ ADMIN được truy cập. Yêu cầu gửi lại email thất bại (FAILED) bằng cách đưa về trạng thái PENDING trong outbox.
            Không yêu cầu request body.
            Khi thực hiện thành công:
            - Chuyển trạng thái email thành PENDING để worker nền quét và gửi lại.
            - Reset attempts về 0, cập nhật nextAttemptAt thành hiện tại, xóa lastError và giải phóng khóa claim.
            - Giữ nguyên nội dung, tiêu đề và địa chỉ người nhận đã được cấu hình trong outbox (nếu cần đổi người nhận, hãy gọi API PUT /recipient trước khi resend).
            Lưu ý:
            - Trả về 200 xác nhận email đã được đưa vào hàng đợi PENDING.
            - Chỉ cho phép gửi lại với email có trạng thái FAILED; các trạng thái khác trả về lỗi 409 EMAIL_NOT_RESENDABLE.
            - Nếu không tìm thấy email theo ID, trả về lỗi 404.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đã đưa email trở lại hàng đợi PENDING để gửi lại"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy email"),
            @ApiResponse(responseCode = "409", description = "EMAIL_NOT_RESENDABLE: chỉ email FAILED mới được gửi lại")
    })
    @PostMapping("/{id}/resend")
    public ResponseEntity<Map<String, String>> resendEmail(
            @Parameter(description = "ID email outbox đang ở trạng thái FAILED", example = "1") @PathVariable long id) {
        emailOutboxStore.forceRetry(id);
        return ResponseEntity.ok(Map.of("message", "Email has been put back to PENDING queue for resend."));
    }

    @Operation(summary = "Hủy xử lý email trong outbox", description = """
            Chỉ ADMIN được truy cập. Không cần body. Đặt status=CANCELLED và xóa claim_token/claim_until;
            không xóa dòng email, không thay attempts, nội dung hoặc trạng thái đơn/thanh toán.
            Code hiện không giới hạn trạng thái đầu vào, nên cả email SENT cũng có thể được đổi nhãn CANCELLED.
            Không thu hồi được thư đã gửi hoặc bảo đảm dừng một lệnh SMTP đang chạy.
            Email CANCELLED không được worker lấy để gửi và không thể gọi resend/retry trực tiếp vì hai API đó chỉ nhận FAILED.
            Nếu ID không tồn tại, câu UPDATE không đổi bản ghi nhưng API vẫn trả 200, hiện chưa báo 404.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đã thực hiện yêu cầu đặt trạng thái CANCELLED"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN")
    })
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Map<String, String>> cancelEmail(
            @Parameter(description = "ID email outbox cần hủy xử lý", example = "1") @PathVariable long id) {
        emailOutboxStore.cancel(id);
        return ResponseEntity.ok(Map.of("message", "Email has been CANCELLED."));
    }

    @Operation(summary = "Sửa địa chỉ người nhận email", description = """
            Chỉ ADMIN được truy cập. Gửi JSON {"recipient":"customer@example.com"}.
            Recipient phải có giá trị không trống; code hiện chưa validate định dạng email hoặc chuẩn hóa khoảng trắng.
            Chỉ đổi địa chỉ recipient trên dòng outbox, không đổi email trong hồ sơ Customer,
            không thay subject/body/status/attempts và không tự gửi lại email.
            Nếu email đang FAILED, sửa recipient rồi gọi resend/retry để đưa về PENDING.
            Không có kiểm tra trạng thái khi sửa; worker đã claim email có thể vẫn dùng địa chỉ cũ trong batch.
            ID không tồn tại hiện vẫn trả 200 do UPDATE không kiểm số bản ghi bị đổi.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đã thực hiện cập nhật recipient"),
            @ApiResponse(responseCode = "400", description = "Thiếu recipient hoặc recipient trống"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN")
    })
    @PutMapping("/{id}/recipient")
    public ResponseEntity<Map<String, String>> updateRecipient(
            @Parameter(description = "ID email outbox cần đổi người nhận", example = "1") @PathVariable long id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Địa chỉ người nhận mới, field recipient bắt buộc không trống",
                    content = @Content(mediaType = "application/json", examples = @ExampleObject(value = "{\"recipient\":\"customer@example.com\"}")))
            @RequestBody Map<String, String> body) {
        String newRecipient = body.get("recipient");
        if (newRecipient == null || newRecipient.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Recipient email is required"));
        }
        emailOutboxStore.updateRecipient(id, newRecipient);
        return ResponseEntity.ok(Map.of("message", "Recipient updated successfully."));
    }

    @Operation(summary = "Đưa email kiểm tra vào hàng đợi SMTP", description = """
            Chỉ ADMIN được truy cập. Truyền recipient qua query, ví dụ /api/admin/emails/test?recipient=customer@example.com;
            không gửi JSON body. Mỗi request tạo một dòng outbox mới với eventKey ngẫu nhiên,
            status=PENDING, attempts=0, nextAttemptAt hiện tại, subject 'Test Mail from Admin' và nội dung kiểm tra cố định.
            API không gửi SMTP trực tiếp và không kiểm định dạng địa chỉ recipient bằng DTO.
            Trả 200 khi đã queue; dùng GET danh sách email để kiểm tra SENT/FAILED sau đó.
            Khi MAIL_ENABLED=false vẫn lưu email PENDING nhưng không có worker gửi.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đã tạo email test trong hàng đợi, chưa xác nhận SMTP thành công"),
            @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc token không hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Không có quyền ADMIN")
    })
    @PostMapping("/test")
    public ResponseEntity<Map<String, String>> sendTestEmail(
            @Parameter(description = "Địa chỉ nhận email test, truyền qua query", example = "customer@example.com", required = true)
            @RequestParam String recipient) {
        emailOutboxStore.queueTestEmail(recipient);
        return ResponseEntity.ok(Map.of("message", "Test email has been queued to " + recipient));
    }
}
