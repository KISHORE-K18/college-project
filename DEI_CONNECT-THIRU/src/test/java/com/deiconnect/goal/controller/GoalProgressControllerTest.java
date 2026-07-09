package com.deiconnect.goal.controller;

import com.deiconnect.goal.dto.CreateProgressRequest;
import com.deiconnect.goal.dto.ProgressResponse;
import com.deiconnect.goal.dto.UpdateProgressRequest;
import com.deiconnect.goal.enums.ProgressStatus;
import com.deiconnect.goal.enums.ProgressTrend;
import com.deiconnect.goal.service.GoalProgressService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GoalProgressController.class)
class GoalProgressControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GoalProgressService progressService;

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
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldCreateProgressSuccessfully() throws Exception {
        CreateProgressRequest request = new CreateProgressRequest("Q1 2026", 25.0, "On track");
        ProgressResponse response = new ProgressResponse(
                500L, 100L, "Q1 2026", 25.0, 5.0, ProgressTrend.STATIC, "On track", ProgressStatus.DRAFT, null, null);

        when(progressService.create(eq(100L), any(CreateProgressRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/goals/100/progress")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.progressId").value(500))
                .andExpect(jsonPath("$.actualValue").value(25.0));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldUpdateProgressSuccessfully() throws Exception {
        UpdateProgressRequest request = new UpdateProgressRequest("Q1 2026", 26.0, "Slight improvement");
        ProgressResponse response = new ProgressResponse(
                500L, 100L, "Q1 2026", 26.0, 4.0, ProgressTrend.IMPROVING, "Slight improvement", ProgressStatus.DRAFT, null, null);

        when(progressService.update(eq(100L), eq(500L), any(UpdateProgressRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/goals/100/progress/500")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actualValue").value(26.0));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldConfirmProgressSuccessfully() throws Exception {
        ProgressResponse response = new ProgressResponse(
                500L, 100L, "Q1 2026", 26.0, 4.0, ProgressTrend.IMPROVING, "Slight improvement", ProgressStatus.CONFIRMED, null, null);

        when(progressService.confirm(100L, 500L)).thenReturn(response);

        mockMvc.perform(put("/api/goals/100/progress/500/confirm")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }
}
