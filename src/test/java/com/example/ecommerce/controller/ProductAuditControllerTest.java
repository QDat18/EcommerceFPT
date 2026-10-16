package com.example.ecommerce.controller;

import com.example.ecommerce.config.JwtTokenProvider;
import com.example.ecommerce.config.SecurityConfig;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.dto.response.ProductAuditResponse;
import com.example.ecommerce.service.ProductAuditService;
import com.example.ecommerce.service.ProductImageUpdateService;
import com.example.ecommerce.service.ProductImportService;
import com.example.ecommerce.service.ProductService;
import com.example.ecommerce.service.TokenBlacklistService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
@Import(SecurityConfig.class)
class ProductAuditControllerTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;
    @MockitoBean ProductService productService;
    @MockitoBean ProductImportService productImportService;
    @MockitoBean ProductImageUpdateService productImageUpdateService;
    @MockitoBean ProductAuditService productAuditService;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean UserDetailsService users;
    @MockitoBean TokenBlacklistService blacklist;

    @Test
    void adminCanGetAuditHistory() throws Exception {
        var log = ProductAuditResponse.builder()
                .id(1L)
                .productId(10L)
                .productName("iPhone 16 Pro")
                .action("CREATE")
                .actionLabel("Tạo sản phẩm")
                .actorUsername("admin")
                .actorRole("Admin")
                .summary("Tạo mới sản phẩm iPhone 16 Pro")
                .timestamp(LocalDateTime.now())
                .build();
        when(productAuditService.getAuditHistory(eq(10L), eq("admin"))).thenReturn(List.of(log));

        mvc.perform(get("/api/products/10/audit-history").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("CREATE"))
                .andExpect(jsonPath("$[0].actorRole").value("Admin"))
                .andExpect(jsonPath("$[0].productName").value("iPhone 16 Pro"));

        verify(productAuditService).getAuditHistory(10L, "admin");
    }

    @Test
    void poCanGetAuditHistory() throws Exception {
        when(productAuditService.getAuditHistory(eq(10L), eq("po_user"))).thenReturn(List.of());

        mvc.perform(get("/api/products/10/audit-history").with(user("po_user").roles("PRODUCT_OWNER")))
                .andExpect(status().isOk());

        verify(productAuditService).getAuditHistory(10L, "po_user");
    }

    @Test
    void normalUserCannotGetAuditHistory() throws Exception {
        mvc.perform(get("/api/products/10/audit-history").with(user("regular_user").roles("USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productAuditService);
    }

    @Test
    void orderResponseDoesNotContainOrderIdFieldWhenSerialized() throws Exception {
        OrderResponse order = OrderResponse.builder()
                .id(123L)
                .customerId(456L)
                .build();
        String json = objectMapper.writeValueAsString(order);
        assertThat(json).contains("\"id\":123");
        assertThat(json).doesNotContain("\"orderId\":");
    }
}
