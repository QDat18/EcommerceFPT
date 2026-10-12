package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.category.CategoryRequest;
import com.example.ecommerce.dto.response.CategoryResponse;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categories;

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(String status) {
        if (!Set.of("ACTIVE", "INACTIVE", "ALL").contains(status)) {
            throw new FieldValidationException("VALIDATION_ERROR", "status", "Dùng ACTIVE, INACTIVE hoặc ALL.");
        }
        return (status.equals("ALL") ? categories.findAllByOrderByDisplayOrderAscIdAsc()
                : categories.findByStatusOrderByDisplayOrderAscIdAsc(status)).stream().map(CategoryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(Long id) {
        return CategoryResponse.from(find(id));
    }

    @Transactional
    public Category requireAssignable(Long id) {
        if (id == null || id <= 0) {
            throw new FieldValidationException("VALIDATION_ERROR", "categoryId", "Chọn danh mục hợp lệ.");
        }
        Category category = categories.findForAssignment(id).orElseThrow(()
                -> new FieldValidationException("CATEGORY_NOT_FOUND", "categoryId", "Danh mục không tồn tại."));
        if (!"ACTIVE".equals(category.getStatus())) {
            throw new FieldValidationException("CATEGORY_INACTIVE", "categoryId", "Danh mục đã ngừng hoạt động.");
        }
        return category;
    }

    @Transactional(readOnly = true)
    public List<Long> validateFilter(List<Long> ids) {
        if (ids == null) {
            return List.of();
        }
        if (ids.isEmpty() || ids.size() > 100 || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new FieldValidationException("VALIDATION_ERROR", "categoryIds", "Gửi từ 1 đến 100 ID danh mục là số nguyên dương.");
        }
        List<Long> unique = ids.stream().distinct().toList();
        if (categories.findAllById(unique).size() != unique.size()) {
            throw new FieldValidationException("CATEGORY_NOT_FOUND", "categoryIds", "Danh sách có danh mục không tồn tại.");
        }
        return unique;
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (categories.existsBySlug(request.getSlug())) {
            throw duplicate();
        }
        Category category = new Category();
        apply(category, request);
        return CategoryResponse.from(save(category));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = find(id);
        if (categories.existsBySlugAndIdNot(request.getSlug(), id)) {
            throw duplicate();
        }
        apply(category, request);
        return CategoryResponse.from(save(category));
    }

    @Transactional
    public void disable(Long id) {
        Category category = find(id);
        category.setStatus("INACTIVE");
        categories.save(category);
    }

    private Category find(Long id) {
        return categories.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục: " + id));
    }

    private void apply(Category category, CategoryRequest request) {
        category.setName(request.getName().trim());
        category.setSlug(request.getSlug());
        category.setDescription(request.getDescription());
        category.setStatus(request.getStatus());
        category.setDisplayOrder(request.getDisplayOrder());
    }

    private Category save(Category category) {
        try {
            return categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException error) {
            // Bean validation covers all other constraints; distinguish a concurrent duplicate slug.
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException constraint
                        && constraint.getConstraintName() != null
                        && Set.of("category_slug_key", "uk_category_slug").contains(constraint.getConstraintName())) {
                    throw duplicate();
                }
            }
            throw error;
        }
    }

    private DuplicateResourceException duplicate() {
        return new DuplicateResourceException("CATEGORY_SLUG_EXISTS", Map.of("slug", "Slug danh mục đã được sử dụng."));
    }
}
