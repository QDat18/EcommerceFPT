package com.example.ecommerce.controller;

import com.example.ecommerce.config.*;
import com.example.ecommerce.dto.response.CustomerResponse;
import com.example.ecommerce.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerController.class)
@Import(SecurityConfig.class)
class MyProfileControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean JwtTokenProvider tokens;
    @MockitoBean UserDetailsService users;
    @MockitoBean TokenBlacklistService blacklist;
    @MockitoBean CustomerService customers;

    @Test @WithMockUser(username="owner",roles="PRODUCT_OWNER")
    void ownerReadsByPrincipalWithoutClientId() throws Exception {
        when(customers.getMyProfile("owner")).thenReturn(CustomerResponse.builder().id(3L).name("Owner").build());
        mvc.perform(get("/api/customers/me")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3));
        verify(customers).getMyProfile("owner");
        verify(customers,never()).getCustomerById(anyLong(),anyString());
    }
    @Test @WithMockUser(username="user",roles="USER")
    void userCanUpdateOnlyNameAndPhoneAndCannotInjectStatusOrIdentity() throws Exception {
        when(customers.updateMyProfile(any(),eq("user"))).thenReturn(CustomerResponse.builder().id(2L).name("New name").build());
        mvc.perform(put("/api/customers/me").contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\" New name \",\"phone\":\"\",\"status\":\"INACTIVE\",\"userId\":1,\"role\":\"ADMIN\",\"email\":\"other@example.com\"}"))
            .andExpect(status().isOk());
        verify(customers).updateMyProfile(argThat(r->r.getName().equals("New name")&&r.getPhone().isEmpty()&&r.getStatus()==null),eq("user"));
    }
    @Test @WithMockUser(username="admin",roles="ADMIN")
    void adminCanReadOwnProfile() throws Exception {
        mvc.perform(get("/api/customers/me")).andExpect(status().isOk());
        verify(customers).getMyProfile("admin");
    }
    @Test @WithMockUser
    void invalidNameAndPhoneReturnFieldErrorsWithoutUpdating() throws Exception {
        mvc.perform(put("/api/customers/me").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \",\"phone\":\"123\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists()).andExpect(jsonPath("$.errors.phone").exists());
        verifyNoInteractions(customers);
    }
    @Test void anonymousCannotReadOrUpdateProfile() throws Exception {
        mvc.perform(get("/api/customers/me")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/customers/me").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Someone\"}"))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(customers);
    }
}
