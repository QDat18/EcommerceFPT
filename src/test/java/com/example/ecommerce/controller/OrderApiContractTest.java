package com.example.ecommerce.controller;

import com.example.ecommerce.config.JwtTokenProvider;
import com.example.ecommerce.config.SecurityConfig;
import com.example.ecommerce.dto.response.InvoiceResponse;
import com.example.ecommerce.dto.response.OrderResponse;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Preserve the public contract when endpoint methods move between controllers. */
@WebMvcTest(controllers = {OrderController.class, PaymentController.class, InvoiceController.class, ReportController.class})
@Import(SecurityConfig.class)
class OrderApiContractTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private OrderService orders;
    @MockitoBean private InvoiceService invoices;
    @MockitoBean private DemoPaymentService demo;
    @MockitoBean private VNPayService vnpay;
    @MockitoBean private JwtTokenProvider tokens;
    @MockitoBean private TokenBlacklistService blacklist;
    @MockitoBean private UserDetailsService users;
    @MockitoBean private ReportService reports;

    @Test
    void invoiceDataPreservesParametersAndActor() throws Exception {
        when(invoices.getInvoiceData(eq(7L), any(), eq("alice")))
                .thenReturn(InvoiceResponse.builder().invoiceNumber("INV-ORD-7").build());
        mvc.perform(get("/api/orders/7/invoice-data").with(user("alice").roles("USER"))
                .param("companyName", "Company").param("taxCode", "123").param("note", "Note"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.invoiceNumber").value("INV-ORD-7"));
        verify(invoices).getInvoiceData(eq(7L), argThat(r -> "Company".equals(r.getCompanyName())
                && "123".equals(r.getTaxCode()) && "Note".equals(r.getNote())), eq("alice"));
    }

    @Test
    void pdfDownloadAndPreviewPreserveHeadersAndBytes() throws Exception {
        byte[] pdf = "%PDF-test".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        when(invoices.generateInvoicePdf(eq(7L), any(), eq("po"))).thenReturn(pdf);
        mvc.perform(get("/api/orders/7/invoice").with(user("po").roles("PRODUCT_OWNER")))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"Invoice-ORD-7.pdf\""))
                .andExpect(content().bytes(pdf));
        mvc.perform(get("/api/orders/7/invoice/preview").with(user("po").roles("PRODUCT_OWNER")))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"Invoice-ORD-7.pdf\""))
                .andExpect(content().bytes(pdf));
    }

    @Test
    void demoPaymentPreservesMethodAndActor() throws Exception {
        when(demo.pay(7L, "alice", "wallet")).thenReturn(OrderResponse.builder().id(7L).build());
        mvc.perform(post("/api/orders/7/pay").with(user("alice").roles("USER")).param("method", "wallet"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(7));
        verify(demo).pay(7L, "alice", "wallet");
    }

    @Test
    void vnpayUrlPreservesDefaultBankAndForwardedAddress() throws Exception {
        when(vnpay.createOrderUrl(7L, "alice", "203.0.113.1", "INTCARD")).thenReturn("https://payment.test");
        mvc.perform(get("/api/orders/7/vnpay-url").with(user("alice").roles("USER"))
                .header("X-Forwarded-For", "203.0.113.1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.url").value("https://payment.test"));
        verify(vnpay).createOrderUrl(7L, "alice", "203.0.113.1", "INTCARD");
    }

    @Test
    void anonymousCallbackPreservesSuccessAndFailureRedirects() throws Exception {
        mvc.perform(get("/api/payment/vnpay-return").param("vnp_TxnRef", "issued"))
                .andExpect(status().isFound()).andExpect(redirectedUrl("http://localhost:3000/orders?payment=success"));
        verify(vnpay).handleVNPayReturn(argThat(p -> "issued".equals(p.get("vnp_TxnRef"))));
        when(vnpay.handleVNPayReturn(anyMap())).thenThrow(new IllegalArgumentException("invalid"));
        mvc.perform(get("/api/payment/vnpay-return").param("vnp_TxnRef", "invalid"))
                .andExpect(status().isFound()).andExpect(redirectedUrl("http://localhost:3000/orders?payment=failed"));
    }

    @Test
    void invoiceAndPaymentStillRequireLoginAndPaymentRejectsProductOwner() throws Exception {
        mvc.perform(get("/api/orders/7/invoice")).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/7/vnpay-url")).andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/7/pay").param("method", "bank")
                .with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
        verifyNoInteractions(invoices, demo, vnpay);
    }

    @Test
    void statusBodyStillOverridesQueryParameters() throws Exception {
        mvc.perform(patch("/api/orders/7/status").with(user("admin").roles("ADMIN"))
                .param("status", "REJECTED").param("note", "query")
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\",\"note\":\"body\"}"))
                .andExpect(status().isOk());
        verify(orders).updateOrderStatus(eq(7L), argThat(r -> r.getStatus() == com.example.ecommerce.enums.OrderStatus.CONFIRMED
                && "body".equals(r.getNote())), eq("admin"));
    }

    @Test
    void dashboardKeepsRouteResponseAndRoles() throws Exception {
        when(reports.getDashboardReport()).thenReturn(com.example.ecommerce.dto.response.ReportDto.builder()
                .totalRevenue(new java.math.BigDecimal("12.34")).totalOrders(3).pendingOrders(1).build());
        mvc.perform(get("/api/reports/dashboard").with(user("po").roles("PRODUCT_OWNER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalRevenue").value(12.34))
                .andExpect(jsonPath("$.totalOrders").value(3)).andExpect(jsonPath("$.pendingOrders").value(1));
        mvc.perform(get("/api/reports/dashboard").with(user("alice").roles("USER")))
                .andExpect(status().isForbidden());
        verify(reports, times(1)).getDashboardReport();
    }
}
