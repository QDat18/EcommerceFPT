package com.example.ecommerce.controller;

import com.example.ecommerce.dto.request.category.CategoryRequest;
import com.example.ecommerce.dto.response.CategoryResponse;
import com.example.ecommerce.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
@Tag(name = "Danh mục Apple", description = "Danh mục động lưu trong database, sản phẩm tham chiếu bằng categoryId.")
public class CategoryController {

    private final CategoryService categories;

    @GetMapping
    @io.swagger.v3.oas.annotations.security.SecurityRequirements
    @Operation(summary = "Danh sách danh mục", description = "Công khai; status=ACTIVE mặc định, INACTIVE hoặc ALL; sắp xếp displayOrder rồi id.")
    public List<CategoryResponse> list(@RequestParam(defaultValue = "ACTIVE") String status) {
        return categories.list(status);
    }

    @GetMapping("/{id}")
    @io.swagger.v3.oas.annotations.security.SecurityRequirements
    @Operation(summary = "Chi tiết danh mục", description = "Công khai; bao gồm danh mục INACTIVE, ID không tồn tại trả 404.")
    public CategoryResponse get(@PathVariable Long id) {
        return categories.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Tạo danh mục", description = "ADMIN; name/slug bắt buộc, slug duy nhất; mặc định status ACTIVE và displayOrder0; lỗi field400, trùng slug409.")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categories.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Sửa danh mục", description = "ADMIN; thay metadata, không thay ID hay chuyển sản phẩm; PUT gửi đủ metadata cần giữ.")
    public CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return categories.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Ngừng hoạt động danh mục", description = "Xóa mềm INACTIVE; giữ sản phẩm và liên kết hiện có, chặn gán danh mục này cho sản phẩm mới.")
    public ResponseEntity<Void> disable(@PathVariable Long id) {
        categories.disable(id);
        return ResponseEntity.noContent().build();
    }
}
