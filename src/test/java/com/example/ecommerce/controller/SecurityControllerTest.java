package com.example.ecommerce.controller;

import com.example.ecommerce.config.JwtTokenProvider;
import com.example.ecommerce.config.SecurityConfig;
import com.example.ecommerce.dto.response.CustomerResponse;
import com.example.ecommerce.dto.response.ProductResponse;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AdminEmailController.class, CustomerController.class, ProductController.class})
@Import(SecurityConfig.class)
class SecurityControllerTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private JwtTokenProvider tokens;
    @MockitoBean private UserDetailsService users;
    @MockitoBean private TokenBlacklistService blacklist;
    @MockitoBean private EmailOutboxStore outbox;
    @MockitoBean private CustomerService customers;
    @MockitoBean private ProductService products;
    @MockitoBean private ProductImportService importer;
    @MockitoBean private ProductImageUpdateService imageUpdates;

    static List<MockHttpServletRequestBuilder> emailRequests() {
        return List.of(get("/api/admin/emails"), post("/api/admin/emails/1/retry"),
                post("/api/admin/emails/1/cancel"),
                put("/api/admin/emails/1/recipient").contentType(MediaType.APPLICATION_JSON).content("{\"recipient\":\"test@example.com\"}"),
                post("/api/admin/emails/test").param("recipient", "test@example.com"));
    }

    @ParameterizedTest
    @MethodSource("emailRequests")
    void anonymousCannotUseAnyAdminEmailOperation(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isUnauthorized());
        verifyNoInteractions(outbox);
    }

    @ParameterizedTest
    @MethodSource("emailRequests")
    void userCannotUseAnyAdminEmailOperation(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request.with(user("alice").roles("USER"))).andExpect(status().isForbidden());
        verifyNoInteractions(outbox);
    }

    @ParameterizedTest
    @MethodSource("emailRequests")
    void adminCanUseEmailOperations(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request.with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void customerReadPassesAuthenticatedActor() throws Exception {
        when(customers.getCustomerById(1L, "alice")).thenReturn(CustomerResponse.builder().id(1L).build());
        mvc.perform(get("/api/customers/1").with(user("alice").roles("USER"))).andExpect(status().isOk());
        verify(customers).getCustomerById(1L, "alice");
        verify(customers, never()).getCustomerById(anyLong());
    }

    @Test
    void duplicateCustomerEmailReturnsSpecificError() throws Exception {
        when(customers.createCustomer(any())).thenThrow(new com.example.ecommerce.exception.DuplicateResourceException(
                "EMAIL_ALREADY_EXISTS", java.util.Map.of("email", "Email đã tồn tại")));
        mvc.perform(post("/api/customers").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Test\",\"email\":\"test@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.errors.email").value("Email đã tồn tại"));
    }

    @Test
    void customerUpdatePassesAdminActor() throws Exception {
        mvc.perform(put("/api/customers/1").with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Alice\",\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk());
        verify(customers).updateCustomer(eq(1L), any(), eq("admin"));
    }

    @Test
    void productMutationsPassAdminActor() throws Exception {
        when(products.createProduct(any(), eq("admin"))).thenReturn(ProductResponse.builder().id(1L).build());
        String body = "{\"name\":\"Product\",\"price\":100,\"stock\":2,\"categoryId\":1}";
        mvc.perform(post("/api/products").with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
        mvc.perform(put("/api/products/1").with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(delete("/api/products/1").with(user("admin").roles("ADMIN"))).andExpect(status().isNoContent());
        verify(products).createProduct(any(), eq("admin"));
        verify(products).updateProduct(eq(1L), any(), eq("admin"));
        verify(products).deleteProduct(1L, "admin");
    }

    @Test
    void productOwnerCrudIsCheckedByServiceScope() throws Exception {
        doThrow(new org.springframework.security.access.AccessDeniedException("Danh mục ngoài phạm vi.")).when(products).deleteProduct(1L,"po");
        mvc.perform(delete("/api/products/1").with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
        verify(products).deleteProduct(1L,"po");
    }

    @Test
    void adminCanUpdateProductWithMultipartImage() throws Exception {
        var data = new org.springframework.mock.web.MockMultipartFile("data", "", "application/json",
                "{\"name\":\"Product\",\"price\":100,\"stock\":2,\"status\":\"ACTIVE\"}".getBytes());
        var image = new org.springframework.mock.web.MockMultipartFile("image", "photo.png", "image/png", new byte[]{1});
        when(imageUpdates.update(eq(1L), any(), any(), eq("admin")))
                .thenReturn(ProductResponse.builder().id(1L).imageUrl("/api/product-images/photo.png").build());
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/products/1").file(data).file(image)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.imageUrl").value("/api/product-images/photo.png"));
        verify(imageUpdates).update(eq(1L), any(), any(), eq("admin"));
    }

    @Test
    void userCannotUploadProductImage() throws Exception {
        var data = new org.springframework.mock.web.MockMultipartFile("data", "", "application/json",
                "{\"name\":\"Product\",\"price\":100,\"stock\":2,\"categoryId\":1}".getBytes());
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/products/1").file(data)
                        .with(user("alice").roles("USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(imageUpdates);
    }
}
