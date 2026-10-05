        package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.order.CreateOrderRequest;
import com.example.ecommerce.dto.request.order.InvoiceExportRequest;
import com.example.ecommerce.dto.request.order.UpdateOrderStatusRequest;
import com.example.ecommerce.dto.response.InvoiceResponse;
import com.example.ecommerce.dto.response.OrderApprovalHistoryResponse;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.enums.OrderStatus;
import com.example.ecommerce.service.InvoiceService;
import com.example.ecommerce.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Đơn hàng (Orders)", description = "APIs quản lý và xử lý vòng đời, phê duyệt đơn hàng")
public class OrderController {
        private final OrderService orderService;
        private final InvoiceService invoiceService;
        private final com.example.ecommerce.service.DemoPaymentService demoPaymentService;

        @Operation(summary = "Tạo đơn hàng mới (Mua hàng)", description = "YÊU CẦU ĐĂNG NHẬP: Người dùng có vai trò USER kèm JWT Bearer Token. "
                        +
                        "Hệ thống sẽ tự động gán Customer tương ứng với User đang đăng nhập (hoặc đối soát nếu truyền customerId), "
                        +
                        "kiểm tra tồn kho và trừ tồn kho tự động, đồng thời khởi tạo phiếu chờ duyệt.", security = @SecurityRequirement(name = "bearerAuth"))
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "201", description = "Tạo đơn hàng thành công, chuyển sang trạng thái PENDING chờ duyệt"),
                        @ApiResponse(responseCode = "400", description = "Dữ liệu không hợp lệ hoặc sản phẩm không đủ tồn kho / Khách hàng INACTIVE"),
                        @ApiResponse(responseCode = "401", description = "Chưa đăng nhập hoặc Token không hợp lệ"),
                        @ApiResponse(responseCode = "403", description = "Không có quyền tạo đơn cho khách hàng khác"),
                        @ApiResponse(responseCode = "404", description = "Không tìm thấy khách hàng hoặc sản phẩm")
        })
        @PostMapping("/orders")
        @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
        public ResponseEntity<OrderResponse> createOrder(
                        @Valid @RequestBody CreateOrderRequest request,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                return new ResponseEntity<>(orderService.createOrder(request, username), HttpStatus.CREATED);
        }

        @Operation(summary = "Xem lịch sử đơn hàng của tôi", description = "Yêu cầu quyền USER. Lấy danh sách phân trang các đơn hàng thuộc về chính tài khoản hiện tại.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping("/orders/my-orders")
        @PreAuthorize("hasRole('USER')")
        public ResponseEntity<Page<OrderResponse>> getMyOrders(
                        @Parameter(description = "Lọc theo trạng thái đơn hàng (PENDING, CONFIRMED, REJECTED, RETURNED, COMPLETED, CANCELLED)", example = "PENDING") @RequestParam(required = false) OrderStatus status,
                        @ParameterObject Pageable pageable,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                return ResponseEntity.ok(orderService.getMyOrders(status, pageable, username));
        }

        @Operation(summary = "Lấy chi tiết đơn hàng theo ID", description = "Cho phép ADMIN, PRODUCT_OWNER hoặc chính USER sở hữu đơn tra cứu thông tin chi tiết một đơn hàng.", security = @SecurityRequirement(name = "bearerAuth"))
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "200", description = "Lấy thông tin thành công"),
                        @ApiResponse(responseCode = "403", description = "Không có quyền xem đơn hàng của người khác"),
                        @ApiResponse(responseCode = "404", description = "Không tìm thấy đơn hàng với ID tương ứng")
        })
        @GetMapping("/orders/{id}")
        @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER', 'USER')")
        public ResponseEntity<OrderResponse> getOrderById(
                        @Parameter(description = "ID của đơn hàng", example = "1") @PathVariable Long id,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                return ResponseEntity.ok(orderService.getOrderById(id, username));
        }

        @Operation(summary = "Danh sách tất cả đơn hàng trong hệ thống", description = "Dành cho ADMIN hoặc PRODUCT_OWNER để theo dõi tất cả đơn hàng, hỗ trợ phân trang và lọc theo trạng thái.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping("/orders")
        @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
        public ResponseEntity<Page<OrderResponse>> getAllOrders(
                        @Parameter(description = "Lọc theo trạng thái đơn hàng", example = "PENDING") @RequestParam(required = false) OrderStatus status,
                        @ParameterObject Pageable pageable) {
                return ResponseEntity.ok(orderService.getAllOrders(status, pageable));
        }

        @Operation(summary = "Danh sách đơn hàng theo khách hàng", description = "Dành cho ADMIN hoặc PRODUCT_OWNER tra cứu lịch sử mua hàng của một khách hàng cụ thể theo customerId.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping("/customers/{customerId}/orders")
        @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
        public ResponseEntity<Page<OrderResponse>> getOrdersByCustomerId(
                        @Parameter(description = "ID của khách hàng", example = "1") @PathVariable Long customerId,
                        @Parameter(description = "Lọc theo trạng thái đơn hàng", example = "CONFIRMED") @RequestParam(required = false) OrderStatus status,
                        @ParameterObject Pageable pageable) {
                return ResponseEntity.ok(orderService.getOrdersByCustomerId(customerId, status, pageable));
        }

        @Operation(summary = "Cập nhật / Phê duyệt trạng thái đơn hàng (Dành riêng cho ADMIN)", description = "Chỉ dành riêng cho ADMIN: Phê duyệt (CONFIRMED), Từ chối (REJECTED), Trả lại (RETURNED), hoặc Hoàn thành (COMPLETED). "
                        +
                        "Product Owner không được phép cập nhật trực tiếp tại đây mà bắt buộc phải xử lý thông qua PO Ticket (/api/po/tickets/...). "
                        +
                        "Khi từ chối hoặc hủy đơn, hệ thống tự động hoàn lại số lượng tồn kho.", security = @SecurityRequirement(name = "bearerAuth"))
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "200", description = "Cập nhật trạng thái thành công"),
                        @ApiResponse(responseCode = "400", description = "Chuyển đổi trạng thái không hợp lệ hoặc thiếu lý do từ chối/trả lại"),
                        @ApiResponse(responseCode = "403", description = "Không có quyền thực hiện thao tác (chỉ ADMIN)")
        })
        @PatchMapping("/orders/{id}/status")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<OrderResponse> updateOrderStatus(
                        @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
                        @Parameter(description = "Trạng thái mới cần chuyển đổi", example = "CONFIRMED") @RequestParam(required = false) OrderStatus status,
                        @Parameter(description = "Ghi chú / Lý do (bắt buộc khi REJECTED hoặc RETURNED)") @RequestParam(required = false) String note,
                        @RequestBody(required = false) UpdateOrderStatusRequest bodyRequest,
                        Principal principal) {
                OrderStatus finalStatus = bodyRequest != null && bodyRequest.getStatus() != null
                                ? bodyRequest.getStatus()
                                : status;
                String finalNote = bodyRequest != null && bodyRequest.getNote() != null ? bodyRequest.getNote() : note;

                UpdateOrderStatusRequest req = UpdateOrderStatusRequest.builder()
                                .status(finalStatus)
                                .note(finalNote)
                                .build();

                String username = principal != null ? principal.getName() : null;
                return ResponseEntity.ok(orderService.updateOrderStatus(id, req, username));
        }

        @Operation(summary = "Xem lịch sử phê duyệt và thay đổi trạng thái của đơn hàng (Audit Log)", description = "Cho phép ADMIN, PRODUCT_OWNER hoặc chính USER sở hữu đơn xem toàn bộ lịch sử ai đã duyệt, khi nào và lý do gì.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping("/orders/{id}/history")
        @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER', 'USER')")
        public ResponseEntity<List<OrderApprovalHistoryResponse>> getOrderHistory(
                        @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                return ResponseEntity.ok(orderService.getOrderApprovalHistory(id, username));
        }

        @Operation(summary = "Lấy dữ liệu hóa đơn mua hàng (JSON)", description = "Cho phép USER (chính chủ), PO hoặc ADMIN lấy thông tin chi tiết hóa đơn dạng JSON để hiển thị trên Web/App.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping("/orders/{id}/invoice-data")
        @PreAuthorize("hasAnyRole('USER', 'PRODUCT_OWNER', 'ADMIN')")
        public ResponseEntity<InvoiceResponse> getInvoiceData(
                        @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
                        @ModelAttribute InvoiceExportRequest request,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                return ResponseEntity.ok(invoiceService.getInvoiceData(id, request, username));
        }

        @Operation(summary = "Tải file PDF hóa đơn mua hàng (Download Invoice)", description = "Tải file PDF hóa đơn chính thức về máy.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping(value = "/orders/{id}/invoice", produces = MediaType.APPLICATION_PDF_VALUE)
        @PreAuthorize("hasAnyRole('USER', 'PRODUCT_OWNER', 'ADMIN')")
        public ResponseEntity<byte[]> downloadInvoice(
                        @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
                        @ModelAttribute InvoiceExportRequest request,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                byte[] pdfBytes = invoiceService.generateInvoicePdf(id, request, username);

                return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION,
                                                "attachment; filename=\"Invoice-ORD-" + id + ".pdf\"")
                                .contentType(MediaType.APPLICATION_PDF)
                                .body(pdfBytes);
        }

        @Operation(summary = "Xem trước hóa đơn trên tab trình duyệt (Preview Invoice)", description = "Mở trực tiếp hóa đơn PDF trên trình duyệt để in hoặc xem trước.", security = @SecurityRequirement(name = "bearerAuth"))
        @GetMapping(value = "/orders/{id}/invoice/preview", produces = MediaType.APPLICATION_PDF_VALUE)
        @PreAuthorize("hasAnyRole('USER', 'PRODUCT_OWNER', 'ADMIN')")
        public ResponseEntity<byte[]> previewInvoice(
                        @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
                        @ModelAttribute InvoiceExportRequest request,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                byte[] pdfBytes = invoiceService.generateInvoicePdf(id, request, username);

                return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION,
                                                "inline; filename=\"Invoice-ORD-" + id + ".pdf\"")
                                .contentType(MediaType.APPLICATION_PDF)
                                .body(pdfBytes);
        }

        @Operation(summary = "Demo thanh toán", description = "Demo thanh toán cho đơn hàng đã được duyệt (CONFIRMED).", security = @SecurityRequirement(name = "bearerAuth"))
        @PostMapping("/orders/{id}/pay")
        @PreAuthorize("hasRole('USER')")
        public ResponseEntity<OrderResponse> payOrder(
                        @Parameter(description = "ID đơn hàng", example = "1") @PathVariable Long id,
                        @Parameter(description = "Phương thức thanh toán (bank hoặc wallet)", example = "bank") @RequestParam String method,
                        Principal principal) {
                String username = principal != null ? principal.getName() : null;
                return ResponseEntity.ok(demoPaymentService.pay(id, username, method));
        }
}
