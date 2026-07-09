package com.deiconnect.erg.controller;

import com.deiconnect.erg.dto.MembershipResponse;
import com.deiconnect.erg.dto.UpdateMembershipRequest;
import com.deiconnect.erg.enums.MembershipRole;
import com.deiconnect.erg.enums.MembershipStatus;
import com.deiconnect.erg.service.ErgMembershipService;
import com.deiconnect.security.JwtAuthenticationFilter;
import com.deiconnect.security.RestAccessDeniedHandler;
import com.deiconnect.security.RestAuthenticationEntryPoint;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ErgMembershipController.class)
class ErgMembershipControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ErgMembershipService membershipService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    @MockBean
    private RestAccessDeniedHandler restAccessDeniedHandler;

    @org.junit.jupiter.api.BeforeEach
    void setUpFilter() throws Exception {
        org.mockito.Mockito.doAnswer(invocation -> {
            jakarta.servlet.ServletRequest request = invocation.getArgument(0);
            jakarta.servlet.ServletResponse response = invocation.getArgument(1);
            jakarta.servlet.FilterChain filterChain = invocation.getArgument(2);
            filterChain.doFilter(request, response);
            return null;
        }).when(jwtAuthenticationFilter).doFilter(org.mockito.Mockito.any(), org.mockito.Mockito.any(), org.mockito.Mockito.any());
    }


    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldJoinErgSuccessfully() throws Exception {
        MembershipResponse response = new MembershipResponse(
                5L, 100L, 1L, "EMP001", MembershipRole.MEMBER, LocalDate.now(), MembershipStatus.ACTIVE, null);

        when(membershipService.join(100L)).thenReturn(response);

        mockMvc.perform(post("/api/ergs/100/memberships")
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.membershipId").value(5))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldLeaveErgSuccessfully() throws Exception {
        doNothing().when(membershipService).leave(100L);

        mockMvc.perform(delete("/api/ergs/100/memberships/me")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "ERG_LEAD")
    void shouldUpdateMembershipSuccessfully() throws Exception {
        UpdateMembershipRequest request = new UpdateMembershipRequest(MembershipRole.CHAPTER_LEAD, MembershipStatus.ACTIVE);
        MembershipResponse response = new MembershipResponse(
                5L, 100L, 1L, "EMP001", MembershipRole.CHAPTER_LEAD, LocalDate.now(), MembershipStatus.ACTIVE, null);

        when(membershipService.update(eq(100L), eq(5L), any(UpdateMembershipRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/ergs/100/memberships/5")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CHAPTER_LEAD"));
    }
}
