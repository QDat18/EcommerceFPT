package com.example.ecommerce.controller;

import com.example.ecommerce.service.ProductImageUpdateService;
import com.example.ecommerce.dto.response.ProductResponse;
import java.security.Principal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "Sản phẩm (Products)")
public class ProductUploadController {
    private final ProductImageUpdateService images;

    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Đã lưu ảnh Cloudinary vào sản phẩm"),
            @ApiResponse(responseCode = "400", description = "INVALID_IMAGE: file không phải JPEG/PNG hợp lệ"),
            @ApiResponse(responseCode = "403", description = "Yêu cầu ADMIN hoặc PO trong phạm vi category"),
            @ApiResponse(responseCode = "404", description = "Không tìm thấy sản phẩm"),
            @ApiResponse(responseCode = "409", description = "CONCURRENT_MODIFICATION: sản phẩm vừa được cập nhật"),
            @ApiResponse(responseCode = "413", description = "IMAGE_TOO_LARGE: ảnh vượt 5 MB"),
            @ApiResponse(responseCode = "502", description = "IMAGE_STORAGE_ERROR: Cloudinary từ chối hoặc upload thất bại, kiểm tra quyền create của API key"),
            @ApiResponse(responseCode = "503", description = "IMAGE_STORAGE_NOT_CONFIGURED: thiếu cấu hình Cloudinary")
    })
    @Operation(summary = "Upload ảnh sản phẩm lên Cloudinary", description = """
            ADMIN hoặc PO được phân công category gửi multipart/form-data với part file là JPEG/PNG hợp lệ, tối đa 5 MB và 25 triệu pixel.
            ID là sản phẩm đã tồn tại. Upload thành công sẽ lưu imageUrl vào sản phẩm đó và trả ProductResponse.
            Chỉ cập nhật ảnh, giữ nguyên tên, giá, tồn kho, danh mục và owner. ID không tồn tại trả 404 trước khi upload.
            Để cập nhật cả thông tin lẫn ảnh, dùng PUT /api/products/{id} multipart/form-data.
            File sai: 400 INVALID_IMAGE; quá lớn: 413 IMAGE_TOO_LARGE;
            thiếu cấu hình: 503 IMAGE_STORAGE_NOT_CONFIGURED; lỗi Cloudinary: 502 IMAGE_STORAGE_ERROR.
            """, security = @SecurityRequirement(name = "bearerAuth"))
    public ProductResponse upload(@PathVariable Long id, @RequestPart("file") MultipartFile file, Principal principal) {
        return images.upload(id, file, principal.getName());
    }
}

