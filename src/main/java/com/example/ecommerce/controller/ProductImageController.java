package com.example.ecommerce.controller;

import com.example.ecommerce.service.ProductImageStorage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/product-images")
@RequiredArgsConstructor
public class ProductImageController {
    private final ProductImageStorage images;

    @Operation(summary = "Xem ảnh sản phẩm đã upload", description = "API công khai. Dùng đường dẫn imageUrl từ response sản phẩm; trả file JPEG/PNG hoặc 404 nếu không tồn tại.")
    @SecurityRequirements
    @GetMapping("/{filename}")
    public ResponseEntity<Resource> image(@PathVariable String filename) {
        Resource resource = images.load(filename);
        MediaType type = filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).header("X-Content-Type-Options", "nosniff").body(resource);
    }
}
