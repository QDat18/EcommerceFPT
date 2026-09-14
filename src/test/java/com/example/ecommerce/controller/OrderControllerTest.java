package com.example.ecommerce.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Test 1: Đặt hàng thành công")
    @WithMockUser(username = "user", roles = {"USER"})
    void testCreateOrder_Success() throws Exception {
        String orderRequestJson = "{" +
                "\"customerId\": 1," +
                "\"items\": [" +
                "  {\"productId\": 1, \"quantity\": 2}" +
                "]" +
                "}";

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderRequestJson))
                .andExpect(status().isCreated()); // Khớp với HttpStatus.CREATED trong Controller[cite: 1]
    }

    @Test
    @DisplayName("Test 2: Thất bại do không đủ hàng tồn kho hoặc thiếu dữ liệu")
    @WithMockUser(username = "user", roles = {"USER"})
    void testCreateOrder_InsufficientStockOrBadRequest() throws Exception {
        // Gửi số lượng mua lớn hoặc giả lập kịch bản lỗi
        String orderRequestJson = "{" +
                "\"customerId\": 1," +
                "\"items\": [" +
                "  {\"productId\": 1, \"quantity\": 999999}" +
                "]" +
                "}";

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderRequestJson))
                .andExpect(status().is4xxClientError());
    }
}