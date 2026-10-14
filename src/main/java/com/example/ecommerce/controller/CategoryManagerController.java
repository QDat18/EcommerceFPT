package com.example.ecommerce.controller;
import com.example.ecommerce.service.CategoryManagerService;
import com.example.ecommerce.dto.request.StrictIntegerDeserializers;
import com.example.ecommerce.enums.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.security.Principal;

@RestController @RequiredArgsConstructor @RequestMapping("/api/admin") @PreAuthorize("hasRole('ADMIN')")
@Tag(name="Phân quyền & Phân công người dùng")
public class CategoryManagerController {
    private final CategoryManagerService managers;
    public record AssignRequest(@NotNull @Size(max=100) @com.fasterxml.jackson.databind.annotation.JsonDeserialize(contentUsing=StrictIntegerDeserializers.LongValue.class) List<@NotNull @Positive Long> categoryIds) {}
    public record UpdateRoleRequest(@NotNull Role role) {}
    public record UpdateStatusRequest(@NotBlank @Pattern(regexp = "^(ACTIVE|INACTIVE)$", message = "Status phải là ACTIVE hoặc INACTIVE") String status) {}

    @GetMapping("/po-assignments") public List<CategoryManagerService.Assignment> list(){return managers.list();}
    @GetMapping("/users/assignment-options") public List<CategoryManagerService.Account> accounts(){return managers.accounts();}

    @Operation(summary="Danh sách người dùng và phân quyền chi tiết")
    @GetMapping("/users")
    public List<CategoryManagerService.UserDetailDto> listUsers() {
        return managers.listUsers();
    }

    @Operation(summary="Chuyển đổi Role (phân quyền) cho người dùng")
    @PutMapping("/users/{userId}/role")
    public CategoryManagerService.UserDetailDto updateRole(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateRoleRequest body,
            Principal principal) {
        return managers.updateRole(userId, body.role(), principal.getName());
    }

    @Operation(summary="Cập nhật trạng thái người dùng (ACTIVE/INACTIVE)")
    @PutMapping("/users/{userId}/status")
    public CategoryManagerService.UserDetailDto updateStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateStatusRequest body,
            Principal principal) {
        return managers.updateStatus(userId, body.status(), principal.getName());
    }

    @Operation(summary="Phân công category cho userId và cấp role PO",description="ADMIN thay toàn bộ danh sách category của userId. USER ACTIVE được cấp PRODUCT_OWNER; không hạ role ADMIN. categoryIds=[] gỡ phân công nhưng giữ role. Mỗi category có một PO, xung đột 409 CATEGORY_ALREADY_ASSIGNED. Không chuyển người duyệt snapshot của đơn hiện có.")
    @PutMapping("/users/{userId}/po-categories")
    public List<CategoryManagerService.Assignment> assign(@PathVariable Long userId,@Valid @RequestBody AssignRequest body,Principal principal){return managers.assign(userId,body.categoryIds(),principal.getName());}
}

