package com.example.ecommerce.controller;
import com.example.ecommerce.service.CategoryManagerService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequiredArgsConstructor @RequestMapping("/api/owner") @PreAuthorize("hasRole('PRODUCT_OWNER')")
public class OwnerWorkspaceController {
    private final CategoryManagerService managers;
    @GetMapping("/categories")
    @Operation(summary="Danh mục được giao cho PO đang đăng nhập",description="Đọc từ category_manager. Không nhận userId tùy ý; PO chỉ xem phân công của chính mình, gồm số sản phẩm và nhóm duyệt đang chờ. Chưa phân công trả array rỗng.")
    public List<CategoryManagerService.ManagedCategory> categories(){return managers.mine();}
}
