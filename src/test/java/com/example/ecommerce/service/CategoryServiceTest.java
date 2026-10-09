package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.category.CategoryRequest;
import com.example.ecommerce.entity.Category;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CategoryServiceTest {
    private final CategoryRepository repo = mock(CategoryRepository.class);
    private final CategoryService service = new CategoryService(repo);
    @Test void rejectsUnknownAndInactiveAssignmentWithFieldErrors() {
        when(repo.findForAssignment(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.requireAssignable(99L)).isInstanceOfSatisfying(FieldValidationException.class,
                error -> { assertThat(error.getCode()).isEqualTo("CATEGORY_NOT_FOUND"); assertThat(error.getErrors()).containsKey("categoryId"); });
        when(repo.findForAssignment(1L)).thenReturn(Optional.of(Category.builder().id(1L).status("INACTIVE").build()));
        assertThatThrownBy(() -> service.requireAssignable(1L)).isInstanceOfSatisfying(FieldValidationException.class,
                error -> assertThat(error.getCode()).isEqualTo("CATEGORY_INACTIVE"));
    }
    @Test void acceptsActiveCategoryAndChecksInvalidFilterIds() {
        var category = Category.builder().id(1L).build();
        when(repo.findForAssignment(1L)).thenReturn(Optional.of(category));
        assertThat(service.requireAssignable(1L)).isSameAs(category);
        assertThatThrownBy(() -> service.validateFilter(List.of(0L))).isInstanceOf(FieldValidationException.class);
        when(repo.findAllById(List.of(1L))).thenReturn(List.of(category));
        assertThat(service.validateFilter(List.of(1L, 1L))).containsExactly(1L);
        assertThatThrownBy(() -> service.validateFilter(List.of(99L))).isInstanceOf(FieldValidationException.class);
    }
    @Test void duplicateSlugIncludesSlugField() {
        var request = new CategoryRequest(); request.setName("iPhone"); request.setSlug("iphone");
        when(repo.existsBySlug("iphone")).thenReturn(true);
        assertThatThrownBy(() -> service.create(request)).isInstanceOfSatisfying(DuplicateResourceException.class,
                error -> { assertThat(error.getCode()).isEqualTo("CATEGORY_SLUG_EXISTS"); assertThat(error.getErrors()).containsKey("slug"); });
        verify(repo, never()).saveAndFlush(any());
    }
    @Test void disablePreservesCategoryAndDoesNotDelete() {
        var category = Category.builder().id(1L).build(); when(repo.findById(1L)).thenReturn(Optional.of(category));
        service.disable(1L); assertThat(category.getStatus()).isEqualTo("INACTIVE");
        verify(repo).save(category); verify(repo, never()).delete(any());
    }
}
