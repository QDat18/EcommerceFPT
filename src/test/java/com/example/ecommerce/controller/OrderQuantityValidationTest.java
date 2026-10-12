package com.example.ecommerce.controller;
import com.example.ecommerce.config.*;
import com.example.ecommerce.service.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.verifyNoInteractions;

@WebMvcTest(controllers={OrderController.class,OrderItemController.class}) @Import(SecurityConfig.class)
class OrderQuantityValidationTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderService orders;
    @MockitoBean OrderItemService items;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean TokenBlacklistService blacklist;
    @MockitoBean UserDetailsService users;
    @ParameterizedTest @ValueSource(strings={"0","-1","100","null","1.5","\"2\"","true","{}","[]","2147483648"})
    void quantityRejectsInvalidJsonTypesAndBoundsOnAllRequests(String quantity)throws Exception{
        mvc.perform(post("/api/orders").with(user("buyer").roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"customerId\":1,\"items\":[{\"productId\":10,\"quantity\":"+quantity+"}]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/orders/1/items").with(user("buyer").roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"productId\":10,\"quantity\":"+quantity+"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(patch("/api/orders/1/items/10").with(user("buyer").roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":"+quantity+"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(orders,items);
    }
}
