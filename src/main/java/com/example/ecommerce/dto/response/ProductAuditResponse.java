package com.example.ecommerce.dto.response;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductAuditResponse {
    private Long id;
    private Long productId;
    private String productName;
    private String action;
    private String actionLabel;
    private String actorUsername;
    private String actorRole;
    private String summary;
    private String changesJson;
    private List<ProductFieldChangeDto> changes;
    private LocalDateTime timestamp;
    private LocalDateTime createdAt;
}
