package com.example.ecommerce.service.impl;

import com.example.ecommerce.dto.response.ProductAuditResponse;
import com.example.ecommerce.dto.response.ProductFieldChangeDto;
import com.example.ecommerce.entity.Product;
import com.example.ecommerce.entity.ProductAuditLog;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.ResourceNotFoundException;
import com.example.ecommerce.repository.ProductAuditLogRepository;
import com.example.ecommerce.repository.ProductRepository;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.service.CategoryManagerService;
import com.example.ecommerce.service.ProductAuditService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductAuditServiceImpl implements ProductAuditService {

    private final ProductAuditLogRepository auditLogRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CategoryManagerService categoryManagers;
    private final ObjectMapper objectMapper;

    private String resolveActorRole(User actor, String username) {
        if (actor != null && actor.getRole() == Role.ADMIN) return "Admin";
        if (actor != null && actor.getRole() == Role.PRODUCT_OWNER) return "PO";
        if (username != null && username.equalsIgnoreCase("admin")) return "Admin";
        return "PO";
    }

    private String resolveActionLabel(String action) {
        if (action == null) return "";
        return switch (action.toUpperCase()) {
            case "CREATE" -> "Tạo sản phẩm";
            case "UPDATE" -> "Cập nhật thông tin";
            case "IMAGE_UPLOAD" -> "Cập nhật hình ảnh";
            case "DEACTIVATE" -> "Ngừng bán";
            case "ACTIVATE" -> "Mở bán lại";
            case "IMPORT" -> "Nhập từ CSV";
            default -> action;
        };
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) return "0 ₫";
        return String.format(Locale.GERMAN, "%,d ₫", amount.longValue());
    }

    private String toJson(List<ProductFieldChangeDto> changes) {
        if (changes == null || changes.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(changes);
        } catch (Exception e) {
            log.warn("Không thể chuyển đổi changes sang JSON", e);
            return null;
        }
    }

    private List<ProductFieldChangeDto> fromJson(String json) {
        if (!StringUtils.hasText(json)) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<ProductFieldChangeDto>>() {});
        } catch (Exception e) {
            log.warn("Không thể đọc changes từ JSON", e);
            return Collections.emptyList();
        }
    }

    @Override
    @Transactional
    public void logCreate(Product product, String username) {
        if (product == null) return;
        String actorName = StringUtils.hasText(username) ? username : "admin";
        User actor = userRepository.findByUsername(actorName).orElse(null);
        String role = resolveActorRole(actor, actorName);

        List<ProductFieldChangeDto> changes = new ArrayList<>();
        changes.add(new ProductFieldChangeDto("name", "Tên sản phẩm", null, product.getName(), null, null));
        changes.add(new ProductFieldChangeDto("price", "Giá bán", null, formatMoney(product.getPrice()), null, product.getPrice()));
        changes.add(new ProductFieldChangeDto("stock", "Tồn kho ban đầu", null, product.getStock(), null, product.getStock()));
        changes.add(new ProductFieldChangeDto("status", "Trạng thái", null, "ACTIVE".equalsIgnoreCase(product.getStatus()) ? "Đang bán" : "Ngừng bán", null, null));
        if (product.getCategory() != null) {
            changes.add(new ProductFieldChangeDto("categoryId", "Danh mục", null, product.getCategory().getName(), null, null));
        }

        String summary = String.format("Tạo mới sản phẩm \"%s\" (Tồn kho ban đầu: %d sản phẩm, Giá bán: %s)",
                product.getName(), product.getStock() != null ? product.getStock() : 0, formatMoney(product.getPrice()));

        ProductAuditLog auditLog = ProductAuditLog.builder()
                .product(product)
                .action("CREATE")
                .actorUsername(actorName)
                .actorRole(role)
                .summary(summary)
                .changesJson(toJson(changes))
                .build();
        auditLogRepository.save(auditLog);
    }

    @Override
    @Transactional
    public void logUpdate(Product oldProduct, Product updatedProduct, String username, String oldCategoryName, String newCategoryName) {
        if (oldProduct == null || updatedProduct == null) return;
        String actorName = StringUtils.hasText(username) ? username : "admin";
        User actor = userRepository.findByUsername(actorName).orElse(null);
        String role = resolveActorRole(actor, actorName);

        List<ProductFieldChangeDto> changes = new ArrayList<>();
        List<String> messages = new ArrayList<>();

        if (!Objects.equals(oldProduct.getName(), updatedProduct.getName())) {
            changes.add(new ProductFieldChangeDto("name", "Tên sản phẩm", oldProduct.getName(), updatedProduct.getName(), null, null));
            messages.add(String.format("Đổi tên sản phẩm từ \"%s\" thành \"%s\"", oldProduct.getName(), updatedProduct.getName()));
        }

        if (!Objects.equals(oldCategoryName, newCategoryName) && newCategoryName != null) {
            changes.add(new ProductFieldChangeDto("categoryId", "Danh mục", oldCategoryName, newCategoryName, null, null));
            messages.add(String.format("Chuyển sang danh mục \"%s\" (danh mục cũ: \"%s\")", newCategoryName, oldCategoryName));
        }

        if (oldProduct.getPrice() != null && updatedProduct.getPrice() != null && oldProduct.getPrice().compareTo(updatedProduct.getPrice()) != 0) {
            BigDecimal diff = updatedProduct.getPrice().subtract(oldProduct.getPrice());
            changes.add(new ProductFieldChangeDto("price", "Giá bán", formatMoney(oldProduct.getPrice()), formatMoney(updatedProduct.getPrice()), oldProduct.getPrice(), updatedProduct.getPrice()));
            if (diff.signum() > 0) {
                messages.add(String.format("Tăng giá bán từ %s lên %s (+%s)", formatMoney(oldProduct.getPrice()), formatMoney(updatedProduct.getPrice()), formatMoney(diff)));
            } else {
                messages.add(String.format("Giảm giá bán từ %s xuống %s (-%s)", formatMoney(oldProduct.getPrice()), formatMoney(updatedProduct.getPrice()), formatMoney(diff.abs())));
            }
        }

        if (!Objects.equals(oldProduct.getStock(), updatedProduct.getStock())) {
            int oldStock = oldProduct.getStock() != null ? oldProduct.getStock() : 0;
            int newStock = updatedProduct.getStock() != null ? updatedProduct.getStock() : 0;
            int diff = newStock - oldStock;
            changes.add(new ProductFieldChangeDto("stock", "Tồn kho", oldStock, newStock, oldStock, newStock));
            if (diff > 0) {
                messages.add(String.format("Thêm %d sản phẩm vào tồn kho (tăng từ %d lên %d)", diff, oldStock, newStock));
            } else if (diff < 0) {
                messages.add(String.format("Giảm %d sản phẩm trong tồn kho (từ %d xuống %d)", Math.abs(diff), oldStock, newStock));
            } else {
                messages.add(String.format("Cập nhật tồn kho: %d sản phẩm", newStock));
            }
        }

        String action = "UPDATE";
        if (!Objects.equals(oldProduct.getStatus(), updatedProduct.getStatus())) {
            String oldStLabel = "ACTIVE".equalsIgnoreCase(oldProduct.getStatus()) ? "Đang bán" : "Ngừng bán";
            String newStLabel = "ACTIVE".equalsIgnoreCase(updatedProduct.getStatus()) ? "Đang bán" : "Ngừng bán";
            changes.add(new ProductFieldChangeDto("status", "Trạng thái", oldStLabel, newStLabel, null, null));
            if ("INACTIVE".equalsIgnoreCase(updatedProduct.getStatus())) {
                action = "DEACTIVATE";
                messages.add("Ngừng bán sản phẩm (chuyển trạng thái sang INACTIVE)");
            } else {
                action = "ACTIVATE";
                messages.add("Mở bán lại sản phẩm trên cửa hàng (chuyển trạng thái sang ACTIVE)");
            }
        }

        if (changes.isEmpty()) {
            return;
        }

        String summary = String.join(" · ", messages);
        ProductAuditLog auditLog = ProductAuditLog.builder()
                .product(updatedProduct)
                .action(action)
                .actorUsername(actorName)
                .actorRole(role)
                .summary(summary)
                .changesJson(toJson(changes))
                .build();
        auditLogRepository.save(auditLog);
    }

    @Override
    @Transactional
    public void logImageUpload(Product product, String oldImageUrl, String newImageUrl, String username) {
        if (product == null) return;
        String actorName = StringUtils.hasText(username) ? username : "admin";
        User actor = userRepository.findByUsername(actorName).orElse(null);
        String role = resolveActorRole(actor, actorName);

        List<ProductFieldChangeDto> changes = new ArrayList<>();
        changes.add(new ProductFieldChangeDto("image", "Ảnh sản phẩm",
                oldImageUrl != null ? "Ảnh hiện tại" : "Chưa có ảnh",
                newImageUrl != null ? newImageUrl : "Đã cập nhật ảnh", null, null));

        String summary = "Cập nhật hình ảnh sản phẩm mới.";
        ProductAuditLog auditLog = ProductAuditLog.builder()
                .product(product)
                .action("IMAGE_UPLOAD")
                .actorUsername(actorName)
                .actorRole(role)
                .summary(summary)
                .changesJson(toJson(changes))
                .build();
        auditLogRepository.save(auditLog);
    }

    @Override
    @Transactional
    public void logDeactivate(Product product, String username) {
        if (product == null) return;
        String actorName = StringUtils.hasText(username) ? username : "admin";
        User actor = userRepository.findByUsername(actorName).orElse(null);
        String role = resolveActorRole(actor, actorName);

        List<ProductFieldChangeDto> changes = new ArrayList<>();
        changes.add(new ProductFieldChangeDto("status", "Trạng thái", "Đang bán", "Ngừng bán", null, null));

        ProductAuditLog auditLog = ProductAuditLog.builder()
                .product(product)
                .action("DEACTIVATE")
                .actorUsername(actorName)
                .actorRole(role)
                .summary("Ngừng bán sản phẩm (chuyển trạng thái sang INACTIVE)")
                .changesJson(toJson(changes))
                .build();
        auditLogRepository.save(auditLog);
    }

    @Override
    @Transactional
    public void logImport(Product product, String username) {
        if (product == null) return;
        String actorName = StringUtils.hasText(username) ? username : "admin";
        User actor = userRepository.findByUsername(actorName).orElse(null);
        String role = resolveActorRole(actor, actorName);

        List<ProductFieldChangeDto> changes = new ArrayList<>();
        changes.add(new ProductFieldChangeDto("name", "Tên sản phẩm", null, product.getName(), null, null));
        changes.add(new ProductFieldChangeDto("price", "Giá bán", null, formatMoney(product.getPrice()), null, product.getPrice()));
        changes.add(new ProductFieldChangeDto("stock", "Tồn kho ban đầu", null, product.getStock(), null, product.getStock()));
        changes.add(new ProductFieldChangeDto("status", "Trạng thái", null, "ACTIVE".equalsIgnoreCase(product.getStatus()) ? "Đang bán" : "Ngừng bán", null, null));

        String summary = String.format("Nhập sản phẩm \"%s\" từ file CSV (Tồn kho: %d, Giá: %s)",
                product.getName(), product.getStock() != null ? product.getStock() : 0, formatMoney(product.getPrice()));

        ProductAuditLog auditLog = ProductAuditLog.builder()
                .product(product)
                .action("IMPORT")
                .actorUsername(actorName)
                .actorRole(role)
                .summary(summary)
                .changesJson(toJson(changes))
                .build();
        auditLogRepository.save(auditLog);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductAuditResponse> getAuditHistory(Long productId, String currentUsername) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy sản phẩm có ID: " + productId));

        if (StringUtils.hasText(currentUsername)) {
            User user = userRepository.findByUsername(currentUsername).orElse(null);
            if (user != null && user.getRole() == Role.PRODUCT_OWNER) {
                Long catId = product.getCategory() == null ? null : product.getCategory().getId();
                if (!categoryManagers.manages(user.getId(), catId)) {
                    throw new AccessDeniedException("Bạn không được phân công quản lý danh mục của sản phẩm này.");
                }
            }
        }

        List<ProductAuditLog> logs = auditLogRepository.findByProductIdOrderByCreatedAtDesc(productId);
        List<ProductAuditResponse> responses = new ArrayList<>();

        for (ProductAuditLog logItem : logs) {
            responses.add(ProductAuditResponse.builder()
                    .id(logItem.getId())
                    .productId(productId)
                    .productName(product.getName())
                    .action(logItem.getAction())
                    .actionLabel(resolveActionLabel(logItem.getAction()))
                    .actorUsername(logItem.getActorUsername())
                    .actorRole(logItem.getActorRole())
                    .summary(logItem.getSummary())
                    .changesJson(logItem.getChangesJson())
                    .changes(fromJson(logItem.getChangesJson()))
                    .timestamp(logItem.getCreatedAt())
                    .createdAt(logItem.getCreatedAt())
                    .build());
        }

        // Backward compatibility: If no logs yet or no CREATE log, synthesize baseline
        boolean hasCreate = responses.stream().anyMatch(r -> "CREATE".equalsIgnoreCase(r.getAction()) || "IMPORT".equalsIgnoreCase(r.getAction()));
        if (!hasCreate && product.getCreatedAt() != null) {
            String ownerName = product.getOwner() != null ? product.getOwner().getUsername() : "admin";
            String role = (product.getOwner() != null && product.getOwner().getRole() == Role.PRODUCT_OWNER) ? "PO" : "Admin";

            // If empty and updatedAt differs from createdAt, synthesize update
            if (responses.isEmpty() && product.getUpdatedAt() != null && !product.getUpdatedAt().isEqual(product.getCreatedAt())) {
                responses.add(ProductAuditResponse.builder()
                        .id(0L)
                        .productId(productId)
                        .productName(product.getName())
                        .action("UPDATE")
                        .actionLabel(resolveActionLabel("UPDATE"))
                        .actorUsername(ownerName)
                        .actorRole(role)
                        .summary(String.format("Cập nhật thông tin sản phẩm (Tồn kho hiện tại: %d sản phẩm, Trạng thái: %s).",
                                product.getStock() != null ? product.getStock() : 0,
                                "ACTIVE".equalsIgnoreCase(product.getStatus()) ? "Đang bán" : "Ngừng bán"))
                        .changes(Collections.emptyList())
                        .timestamp(product.getUpdatedAt())
                        .createdAt(product.getUpdatedAt())
                        .build());
            }

            responses.add(ProductAuditResponse.builder()
                    .id(0L)
                    .productId(productId)
                    .productName(product.getName())
                    .action("CREATE")
                    .actionLabel(resolveActionLabel("CREATE"))
                    .actorUsername(ownerName)
                    .actorRole(role)
                    .summary(String.format("Tạo mới sản phẩm \"%s\" (Tồn kho ban đầu: %d sản phẩm, Danh mục: %s).",
                            product.getName(),
                            product.getStock() != null ? product.getStock() : 0,
                            product.getCategory() != null ? product.getCategory().getName() : "Chưa phân loại"))
                    .changes(Collections.emptyList())
                    .timestamp(product.getCreatedAt())
                    .createdAt(product.getCreatedAt())
                    .build());
        }

        responses.sort((a, b) -> {
            if (a.getTimestamp() == null || b.getTimestamp() == null) return 0;
            return b.getTimestamp().compareTo(a.getTimestamp());
        });

        return responses;
    }
}
