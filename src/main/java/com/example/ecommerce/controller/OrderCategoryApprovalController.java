package com.example.ecommerce.controller;
import com.example.ecommerce.service.OrderCategoryApprovalService;
import com.example.ecommerce.dto.response.OrderResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.security.Principal;
@RestController @RequiredArgsConstructor @RequestMapping("/api/orders/{orderId}/approval-groups")
@io.swagger.v3.oas.annotations.tags.Tag(name="Duyệt đơn theo nhóm danh mục")
public class OrderCategoryApprovalController {
    private final OrderCategoryApprovalService approvals;
    public record Decision(@Size(max=500) String note){}
    @GetMapping @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER','USER')")
    @io.swagger.v3.oas.annotations.Operation(summary="Xem các nhóm duyệt của đơn",description="USER chính chủ, PO có nhóm được giao hoặc ADMIN. Trả snapshot category/PO, trạng thái, người duyệt, thời điểm, ghi chú và productIds.")
    public List<OrderCategoryApprovalService.Group> list(@PathVariable Long orderId,Principal principal){return approvals.list(orderId,principal.getName());}
    @PostMapping("/{groupId}/approve") @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    @io.swagger.v3.oas.annotations.Operation(summary="Duyệt nhóm được giao",description="PO chỉ duyệt nhóm snapshot của mình; ADMIN được duyệt thay. Chỉ order PENDING; tất cả nhóm APPROVED mới cho checkout. Lặp lại nhóm APPROVED khi order còn PENDING không thêm audit.")
    public OrderResponse approve(@PathVariable Long orderId,@PathVariable Long groupId,@Valid @RequestBody(required=false) Decision body,Principal principal){return approvals.decide(orderId,groupId,true,body==null?null:body.note(),principal.getName());}
    @PostMapping("/{groupId}/reject") @PreAuthorize("hasAnyRole('ADMIN','PRODUCT_OWNER')")
    @io.swagger.v3.oas.annotations.Operation(summary="Từ chối nhóm và hủy toàn đơn",description="Lý do note bắt buộc, tối đa 500 ký tự. PO chỉ từ chối nhóm được giao còn PENDING; ADMIN được xử lý thay. Hủy toàn đơn và hoàn stock cùng transaction, không tự bỏ một phần sản phẩm.")
    public OrderResponse reject(@PathVariable Long orderId,@PathVariable Long groupId,@Valid @RequestBody Decision body,Principal principal){return approvals.decide(orderId,groupId,false,body.note(),principal.getName());}
}
