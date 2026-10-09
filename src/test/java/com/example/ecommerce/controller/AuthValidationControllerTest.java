package com.example.ecommerce.controller;

import com.example.ecommerce.config.JwtTokenProvider;
import com.example.ecommerce.config.SecurityConfig;
import com.example.ecommerce.exception.DuplicateResourceException;
import com.example.ecommerce.service.AuthService;
import com.example.ecommerce.service.TokenBlacklistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthValidationControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean UserDetailsService users;
    @MockitoBean TokenBlacklistService blacklist;
    @MockitoBean AuthService auth;
    private static final String VALID = """
            {"username":"customer01","password":"Password123!","email":"test@example.com","phone":"0987537211"}
            """;

    @Test void validRegistrationStillReturns201Text() throws Exception {
        when(auth.register(any())).thenReturn("Đăng ký thành công");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated()).andExpect(content().string("Đăng ký thành công"));
    }

    @Test void emptyPhoneReturnsSpecificMessageAndField() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID.replace("0987537211", "")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Số điện thoại không được để trống"))
                .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không được để trống"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"));
        verifyNoInteractions(auth);
    }

    @Test void missingEmailAndPhoneAreBothReported() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"customer01\",\"password\":\"Password123!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Email không được để trống"))
                .andExpect(jsonPath("$.errors.phone").value("Số điện thoại không được để trống"));
        verifyNoInteractions(auth);
    }

    @Test void malformedEmailAndNineDigitPhoneAreRejected() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("test@example.com", "not-an-email").replace("0987537211", "098753721")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("Email không đúng định dạng"))
                .andExpect(jsonPath("$.errors.phone").exists());
    }

    @Test void internationalVietnamesePhoneIsAccepted() throws Exception {
        when(auth.register(any())).thenReturn("OK");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID.replace("0987537211", "+84987537211")))
                .andExpect(status().isCreated());
    }

    @Test void allPasswordRulesForOneFieldArePreserved() throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("Password123!", "abc")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(body).contains("ít nhất 8 ký tự", "chữ hoa A-Z");
    }

    @Test void duplicateEmailReturns409WithFieldAndStableCode() throws Exception {
        when(auth.register(any())).thenThrow(new DuplicateResourceException("EMAIL_ALREADY_EXISTS", Map.of("email", "Email đã tồn tại")));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.message").value("Email đã tồn tại"))
                .andExpect(jsonPath("$.errors.email").value("Email đã tồn tại"));
    }

    @Test void duplicateUsernameReturnsSpecificField() throws Exception {
        when(auth.register(any())).thenThrow(new DuplicateResourceException("USERNAME_ALREADY_EXISTS", Map.of("username", "Tên đăng nhập đã tồn tại")));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errors.username").value("Tên đăng nhập đã tồn tại"));
    }

    @Test void malformedJsonReportsSyntaxWithoutEchoingPassword() throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"PRIVATE_VALUE_NOT_FOR_ERRORS\", \"username\": }"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_JSON"))
                .andExpect(jsonPath("$.errors.body").exists())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(body).contains("JSON không đúng cú pháp", "dòng", "cột").doesNotContain("PRIVATE_VALUE_NOT_FOR_ERRORS");
        verifyNoInteractions(auth);
    }

    @Test void wrongJsonFieldTypeNamesTheField() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID.replace("\"0987537211\"", "{}")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.phone").value("Trường phone phải là chuỗi ký tự"));
        verifyNoInteractions(auth);
    }
}
