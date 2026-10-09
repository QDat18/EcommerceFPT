package com.example.ecommerce.controller;

import com.example.ecommerce.config.*;
import com.example.ecommerce.exception.FieldValidationException;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {CategoryController.class, ProductController.class})
@Import(SecurityConfig.class)
class CategoryControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CategoryService categories;
    @MockitoBean ProductService products;
    @MockitoBean ProductImportService importer;
    @MockitoBean ProductImageUpdateService imageUpdates;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean UserDetailsService users;
    @MockitoBean TokenBlacklistService blacklist;
    @Test void publicReadAndAdminOnlyMutation() throws Exception {
        mvc.perform(get("/api/categories")).andExpect(status().isOk());
        mvc.perform(delete("/api/categories/1").with(user("user").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/categories/1").with(user("owner").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/categories/1").with(user("admin").roles("ADMIN"))).andExpect(status().isNoContent());
        verify(categories).disable(1L);
    }
    @Test void invalidCategoryMetadataReturnsAllFields() throws Exception {
        mvc.perform(post("/api/categories").with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"slug\":\"Bad Slug\",\"status\":\"BROKEN\",\"displayOrder\":-1}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("errors.name").exists()).andExpect(jsonPath("errors.slug").exists())
            .andExpect(jsonPath("errors.status").exists()).andExpect(jsonPath("errors.displayOrder").exists());
        verifyNoInteractions(categories);
    }
    @Test void productRequiresIdAndRejectsLegacyCategoryLabel() throws Exception {
        mvc.perform(post("/api/products").with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"iPhone\",\"price\":100,\"stock\":1,\"category\":\"iPhone\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("errors.categoryId").exists())
            .andExpect(jsonPath("errors.category").exists());
        verifyNoInteractions(products);
    }
    @Test void fractionalIdsAndDisplayOrdersAreRejectedRatherThanTruncated() throws Exception {
        mvc.perform(post("/api/products").with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"iPhone\",\"price\":100,\"stock\":1,\"categoryId\":1.5}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("errors.categoryId").exists());
        mvc.perform(put("/api/products/10").with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"iPhone\",\"categoryId\":\"1\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("errors.categoryId").exists());
        mvc.perform(post("/api/categories").with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"iPhone\",\"slug\":\"iphone\",\"displayOrder\":1.5}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("errors.displayOrder").exists());
        verifyNoInteractions(products, categories);
    }
    @Test void fieldErrorAndBadQueryReachStandardApiEnvelope() throws Exception {
        when(products.createProduct(any(),anyString())).thenThrow(new FieldValidationException("CATEGORY_INACTIVE","categoryId","Danh mục đã ngừng hoạt động."));
        mvc.perform(post("/api/products").with(user("admin").roles("ADMIN"))
            .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"iPhone\",\"price\":100,\"stock\":1,\"categoryId\":1}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("code").value("CATEGORY_INACTIVE"))
            .andExpect(jsonPath("errors.categoryId").value("Danh mục đã ngừng hoạt động."));
        mvc.perform(get("/api/products").param("categoryIds","iphone"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("errors.categoryIds").exists());
        mvc.perform(get("/api/products").param("categories","iPhone"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("errors.categories").exists());
    }
}
