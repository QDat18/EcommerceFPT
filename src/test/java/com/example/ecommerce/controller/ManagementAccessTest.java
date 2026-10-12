package com.example.ecommerce.controller;
import com.example.ecommerce.config.*;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers={OrderController.class,CustomerController.class,DashboardController.class,PaymentMethodController.class,OrderCreationApprovalController.class})
@Import(SecurityConfig.class)
class ManagementAccessTest {
 @Autowired MockMvc mvc;
 @MockitoBean JwtTokenProvider tokens;
 @MockitoBean UserDetailsService users;
 @MockitoBean TokenBlacklistService blacklist;
 @MockitoBean OrderService orders;
 @MockitoBean CustomerService customers;
 @MockitoBean DashboardService dashboard;
 @MockitoBean CategoryManagerService categoryManagers;
 @MockitoBean PaymentMethodService paymentMethods;
 @MockitoBean OrderCreationApprovalService creationApproval;
 @Test void onlyManagersCanApproveCreation() throws Exception {
  mvc.perform(post("/api/orders/1/approve").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
  mvc.perform(post("/api/orders/1/approve").with(user("owner").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
  mvc.perform(post("/api/orders/1/approve").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
 }
 @Test void cashCollectionRequiresManagerAndMethodInputIsValidated() throws Exception {
  mvc.perform(post("/api/orders/1/cash/confirm").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
  mvc.perform(post("/api/orders/1/cash/confirm").with(user("owner").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
  mvc.perform(post("/api/orders/1/cash/confirm").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
  mvc.perform(put("/api/orders/1/payment-method").with(user("buyer").roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"method\":\"UNKNOWN\"}")).andExpect(status().isBadRequest());
 }
 @Test void ownerCanReadDashboardAndCustomersAndApprove() throws Exception {
  mvc.perform(get("/api/admin/dashboard").with(user("owner").roles("PRODUCT_OWNER"))).andExpect(status().isOk());
  mvc.perform(get("/api/customers").with(user("owner").roles("PRODUCT_OWNER"))).andExpect(status().isOk());
  mvc.perform(get("/api/customers/2").with(user("owner").roles("PRODUCT_OWNER"))).andExpect(status().isOk());
  mvc.perform(patch("/api/orders/1/status").with(user("owner").roles("PRODUCT_OWNER")).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\"}")).andExpect(status().isForbidden());
 }
 @Test void userCannotAccessManagementAndOwnerCannotEditCustomers() throws Exception {
  mvc.perform(get("/api/admin/dashboard").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
  mvc.perform(get("/api/orders").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
  mvc.perform(patch("/api/orders/1/status").with(user("buyer").roles("USER")).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CONFIRMED\"}")).andExpect(status().isForbidden());
  mvc.perform(put("/api/customers/2").with(user("owner").roles("PRODUCT_OWNER")).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Changed\"}")).andExpect(status().isForbidden());
 }
}
