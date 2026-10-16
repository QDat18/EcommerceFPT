package com.example.ecommerce.controller;

import com.example.ecommerce.config.*;
import com.example.ecommerce.entity.Voucher;
import com.example.ecommerce.repository.VoucherRepository;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminVoucherController.class)
@Import(SecurityConfig.class)
class AdminVoucherControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean VoucherRepository voucherRepository;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean UserDetailsService users;
    @MockitoBean TokenBlacklistService blacklist;

    @Test
    void createVoucherResetsIdAndVersionEvenWhenProvidedInBody() throws Exception {
        when(voucherRepository.findByCodeIgnoreCase("TESTVOUCHER")).thenReturn(Optional.empty());
        when(voucherRepository.save(any(Voucher.class))).thenAnswer(invocation -> {
            Voucher v = invocation.getArgument(0);
            v.setId(99L);
            return v;
        });

        String payload = """
            {
              "id": 1,
              "version": 0,
              "code": "TESTVOUCHER",
              "discountPercentage": 0,
              "discountAmount": 50000,
              "maxUsage": 5,
              "currentUsage": 0,
              "validFrom": "2026-10-16T02:10:16.846",
              "validTo": "2026-10-28T02:10:16.846",
              "isActive": true
            }
            """;

        mvc.perform(post("/api/admin/vouchers")
                .with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(99))
                .andExpect(jsonPath("$.code").value("TESTVOUCHER"));

        ArgumentCaptor<Voucher> captor = ArgumentCaptor.forClass(Voucher.class);
        verify(voucherRepository).save(captor.capture());
        Voucher saved = captor.getValue();
        assertEquals("TESTVOUCHER", saved.getCode());
        assertEquals(0, saved.getVersion());
        assertEquals(Integer.valueOf(0), saved.getCurrentUsage());
    }

    @Test
    void createVoucherRejectsDuplicateCode() throws Exception {
        Voucher existing = Voucher.builder().id(10L).code("EXISTING").build();
        when(voucherRepository.findByCodeIgnoreCase("EXISTING")).thenReturn(Optional.of(existing));

        String payload = """
            {
              "code": "existing",
              "discountAmount": 10000
            }
            """;

        mvc.perform(post("/api/admin/vouchers")
                .with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VOUCHER_CODE_EXISTS"));

        verify(voucherRepository, never()).save(any());
    }

    @Test
    void createVoucherRejectsEmptyCode() throws Exception {
        String payload = """
            {
              "code": "   ",
              "discountAmount": 10000
            }
            """;

        mvc.perform(post("/api/admin/vouchers")
                .with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verify(voucherRepository, never()).save(any());
    }
}
