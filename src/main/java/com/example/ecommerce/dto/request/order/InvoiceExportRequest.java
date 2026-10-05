package com.example.ecommerce.dto.request.order;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceExportRequest {
    @Schema(description = "Định dạng xuất (PDF hoặc JSON)", example = "PDF")
    private String format;

    @Schema(description = "Tên công ty xuất hóa đơn", example = "Công ty Cổ phần FPT")
    private String companyName;

    @Schema(description = "Mã số thuế doanh nghiệp", example = "0101248141")
    private String taxCode;

    @Schema(description = "Ghi chú thêm trên hóa đơn", example = "Giao hàng giờ hành chính")
    private String note;
}
