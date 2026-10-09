package com.example.ecommerce.dto.response;

import com.example.ecommerce.entity.Category;
import java.time.LocalDateTime;

public record CategoryResponse(Long id, String name, String slug, String description,
                               String status, Integer displayOrder, LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getSlug(), c.getDescription(),
                c.getStatus(), c.getDisplayOrder(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
