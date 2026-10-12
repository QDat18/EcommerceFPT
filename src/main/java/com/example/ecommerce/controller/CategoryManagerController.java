package com.example.ecommerce.controller;
import com.example.ecommerce.service.CategoryManagerService;
import com.example.ecommerce.dto.request.StrictIntegerDeserializers;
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
@Tag(name="Phân công PO theo danh mục")
public class CategoryManagerController {
    private final CategoryManagerService managers;
    public record AssignRequest(@NotNull @Size(max=100) @com.fasterxml.jackson.databind.annotation.JsonDeserialize(contentUsing=StrictIntegerDeserializers.LongValue.class) List<@NotNull @Positive Long> categoryIds) {}
    @GetMapping("/po-assignments") public List<CategoryManagerService.Assignment> list(){return managers.list();}
    @GetMapping("/users/assignment-options") public List<CategoryManagerService.Account> accounts(){return managers.accounts();}
    @Operation(summary="Phân công category cho userId và cấp role PO",description="ADMIN thay toàn bộ danh sách category của userId. USER ACTIVE được cấp PRODUCT_OWNER; không hạ role ADMIN. categoryIds=[] gỡ phân công nhưng giữ role. Mỗi category có một PO, xung đột 409 CATEGORY_ALREADY_ASSIGNED. Không chuyển người duyệt snapshot của đơn hiện có.")
    @PutMapping("/users/{userId}/po-categories")
    public List<CategoryManagerService.Assignment> assign(@PathVariable Long userId,@Valid @RequestBody AssignRequest body,Principal principal){return managers.assign(userId,body.categoryIds(),principal.getName());}
}
