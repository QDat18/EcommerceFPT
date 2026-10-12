package com.example.ecommerce.controller;

import com.example.ecommerce.config.*;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductUploadController.class)
@Import(SecurityConfig.class)
class ProductUploadControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ProductImageUpdateService images;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean UserDetailsService users;
    @MockitoBean TokenBlacklistService blacklist;

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "image.png", "image/png", new byte[]{1});
    }

    @Test void adminReceivesUploadedUrl() throws Exception {
        var product = new com.example.ecommerce.dto.response.ProductResponse();
        product.setImageUrl("https://res.cloudinary.com/test/image.png");
        when(images.upload(eq(10L), any(), eq("admin"))).thenReturn(product);
        mvc.perform(multipart("/api/products/10/image").file(file()).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("imageUrl").value("https://res.cloudinary.com/test/image.png"));
        verify(images).upload(eq(10L), any(), eq("admin"));
    }

    @Test void userAndOwnerCannotUpload() throws Exception {
        for (String role : new String[]{"USER"}) {
            mvc.perform(multipart("/api/products/10/image").file(file()).with(user("other").roles(role)))
                    .andExpect(status().isForbidden());
        }
        verifyNoInteractions(images);
    }
}
