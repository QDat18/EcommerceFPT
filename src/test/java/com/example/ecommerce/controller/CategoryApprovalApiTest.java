package com.example.ecommerce.controller;
import com.example.ecommerce.config.*;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@WebMvcTest(controllers={CategoryManagerController.class,OrderCategoryApprovalController.class,OwnerWorkspaceController.class}) @Import(SecurityConfig.class)
class CategoryApprovalApiTest {
 @Autowired MockMvc mvc;
 @MockitoBean CategoryManagerService managers;
 @MockitoBean OrderCategoryApprovalService groups;
 @MockitoBean JwtTokenProvider tokens;
 @MockitoBean UserDetailsService users;
 @MockitoBean TokenBlacklistService blacklist;
 @Test void ownerWorkspaceUsesCurrentIdentityAndRejectsOtherRoles() throws Exception {
  when(managers.mine()).thenReturn(java.util.List.of(new CategoryManagerService.ManagedCategory(1L,"iPhone","iphone","ACTIVE",1,4L,2L)));
  mvc.perform(get("/api/owner/categories").with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isOk()).andExpect(jsonPath("$[0].pendingGroupCount").value(2));
  mvc.perform(get("/api/owner/categories").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
  mvc.perform(get("/api/owner/categories").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
  verify(managers,times(1)).mine();
 }
 @Test void assignmentIsAdminOnlyAndStrictIntegerIds() throws Exception {
  mvc.perform(put("/api/admin/users/3/po-categories").with(user("po").roles("PRODUCT_OWNER")).contentType(MediaType.APPLICATION_JSON).content("{\"categoryIds\":[1]}" )).andExpect(status().isForbidden());
  mvc.perform(put("/api/admin/users/3/po-categories").with(user("admin").roles("ADMIN")).contentType(MediaType.APPLICATION_JSON).content("{\"categoryIds\":[1.5]}" )).andExpect(status().isBadRequest());
  verifyNoInteractions(managers);
 }
 @Test void userCannotDecideGroups() throws Exception {
  mvc.perform(post("/api/orders/1/approval-groups/2/approve").with(user("buyer").roles("USER"))).andExpect(status().isForbidden());
  verifyNoInteractions(groups);
 }
 @Test void poCanCallDecisionButServiceChecksAssignment() throws Exception {
  doThrow(new org.springframework.security.access.AccessDeniedException("Nhóm không thuộc PO.")).when(groups).decide(1L,2L,true,null,"po");
  mvc.perform(post("/api/orders/1/approval-groups/2/approve").with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
 }
 @Test void rejectionNoteLengthIsValidated() throws Exception {
  mvc.perform(post("/api/orders/1/approval-groups/2/reject").with(user("po").roles("PRODUCT_OWNER")).contentType(MediaType.APPLICATION_JSON).content("{\"note\":\""+"a".repeat(501)+"\"}")).andExpect(status().isBadRequest());
  verifyNoInteractions(groups);
 }
 @Test void userAndAdminCanAcceptApprovedGroups() throws Exception {
  mvc.perform(post("/api/orders/1/approval-groups/accept-approved").with(user("buyer").roles("USER"))).andExpect(status().isOk());
  verify(groups).proceedApproved(1L,"buyer");
  mvc.perform(post("/api/orders/1/approval-groups/accept-approved").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
  verify(groups).proceedApproved(1L,"admin");
 }
 @Test void poCannotAcceptApprovedGroups() throws Exception {
  mvc.perform(post("/api/orders/1/approval-groups/accept-approved").with(user("po").roles("PRODUCT_OWNER"))).andExpect(status().isForbidden());
 }
}
