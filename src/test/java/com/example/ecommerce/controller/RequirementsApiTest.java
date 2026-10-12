package com.example.ecommerce.controller;
import com.example.ecommerce.config.*;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.ReportDefinitionRepository;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.*;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@WebMvcTest(controllers={OrderItemController.class,CheckoutController.class,PaymentCallbackController.class,RevenueReportController.class,DashboardController.class,AdminEmailController.class})
@Import(SecurityConfig.class)
class RequirementsApiTest {
    @org.junit.jupiter.api.BeforeEach void adminDashboardScope(){when(categoryManagers.currentPO()).thenReturn(null);}
    @MockitoBean com.example.ecommerce.service.CategoryManagerService categoryManagers;
    @Autowired private MockMvc mvc;
    @MockitoBean private JwtTokenProvider tokens;
    @MockitoBean private UserDetailsService users;
    @MockitoBean private TokenBlacklistService blacklist;
    @MockitoBean private OrderItemService items;
    @MockitoBean private CheckoutService checkout;
    @MockitoBean private PaymentService payments;
    @MockitoBean private ReportDefinitionRepository definitions;
    @MockitoBean private JasperReportService reports;
    @MockitoBean private DashboardService dashboard;
    @MockitoBean private EmailOutboxStore outbox;
    @Test void quantityValidationAndStockErrorsHaveRequirementCodes() throws Exception {
        mvc.perform(post("/api/orders/1/items").with(user("buyer").roles("USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"productId\":10,\"quantity\":100}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        when(items.add(1L,10L,2,"buyer")).thenThrow(new BusinessRuleException(HttpStatus.CONFLICT,"INSUFFICIENT_STOCK","Stock insufficient"));
        mvc.perform(post("/api/orders/1/items").with(user("buyer").roles("USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"productId\":10,\"quantity\":2}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }
    @Test void missingCheckoutKeyIsPassedToServiceAndReturnsRequiredError() throws Exception {
        when(checkout.checkout(eq(1L),isNull(),eq("buyer"))).thenThrow(new BusinessRuleException(HttpStatus.BAD_REQUEST,"IDEMPOTENCY_KEY_REQUIRED","Missing key"));
        mvc.perform(post("/api/orders/1/checkout").with(user("buyer").roles("USER")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));
    }
    @Test void signedCallbackRouteIsPublicButInvalidSignatureReturns401() throws Exception {
        doThrow(new BusinessRuleException(HttpStatus.UNAUTHORIZED,"INVALID_SIGNATURE","Invalid signature")).when(payments).callback(any());
        mvc.perform(post("/api/payments/callback").contentType(MediaType.APPLICATION_JSON)
                .content("{\"paymentId\":1,\"orderId\":1,\"amount\":100,\"result\":\"SUCCESS\",\"signature\":\"bad\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));
    }
    @Test void dashboardSupportsManagersAndRevenueReportIsAdminOnly() throws Exception {
        mvc.perform(get("/api/admin/dashboard").with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isOk());
        mvc.perform(get("/api/reports/RPT_REVENUE_DAILY").with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
        verify(dashboard).get(any(),eq("parallel"));
        verifyNoInteractions(definitions);
    }
    @Test void partialDashboardIs200AndRejectedDashboardIs503() throws Exception {
        when(dashboard.get(any(),eq("parallel"))).thenReturn(Map.of("partial",true,"failedParts",List.of("top5Products")));
        mvc.perform(get("/api/admin/dashboard").with(user("admin").roles("ADMIN")).header("X-Trace-Id","api-test"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.partial").value(true)).andExpect(header().string("X-Trace-Id","api-test"));
        when(dashboard.get(any(),eq("parallel"))).thenThrow(new BusinessRuleException(HttpStatus.SERVICE_UNAVAILABLE,"DASHBOARD_BUSY","Busy"));
        mvc.perform(get("/api/admin/dashboard").with(user("admin").roles("ADMIN")))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("DASHBOARD_BUSY"));
    }
    @Test void invalidReportReturnsEveryError() throws Exception {
        when(reports.export(anyString(),anyString(),anyMap())).thenThrow(new ReportParamsException(List.of(
                Map.of("param","fromDate","reason","REQUIRED"),Map.of("param","toDate","reason","INVALID_FORMAT","expected","yyyy-MM-dd"))));
        mvc.perform(post("/api/reports/RPT_REVENUE_DAILY/export").with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"format\":\"PDF\",\"params\":{\"toDate\":\"bad\"}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REPORT_PARAMS"))
                .andExpect(jsonPath("$.errors.length()").value(2));
    }
    @Test void resendIsAdminOnlyAndRejectsNonFailedEmails() throws Exception {
        mvc.perform(post("/api/admin/emails/1/resend").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
        doThrow(new BusinessRuleException(HttpStatus.CONFLICT,"EMAIL_NOT_RESENDABLE","Not failed")).when(outbox).forceRetry(1L);
        mvc.perform(post("/api/admin/emails/1/resend").with(user("admin").roles("ADMIN")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_NOT_RESENDABLE"));
    }
}
