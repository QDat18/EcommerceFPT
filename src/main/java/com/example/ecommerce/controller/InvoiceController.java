package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.order.InvoiceExportRequest;
import com.example.ecommerce.dto.response.InvoiceResponse;
import com.example.ecommerce.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Hóa đơn (Invoices)", description = "APIs dữ liệu, tải và xem trước hóa đơn")
public class InvoiceController {
    private final InvoiceService invoiceService;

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

}
