package com.deiconnect.goal.controller;

import com.deiconnect.goal.dto.CreateGoalRequest;
import com.deiconnect.goal.dto.GoalResponse;
import com.deiconnect.goal.dto.UpdateGoalRequest;
import com.deiconnect.goal.enums.GoalDimension;
import com.deiconnect.goal.enums.GoalStatus;
import com.deiconnect.goal.service.DEIGoalService;
import com.deiconnect.security.JwtAuthenticationFilter;
import com.deiconnect.security.RestAccessDeniedHandler;
import com.deiconnect.security.RestAuthenticationEntryPoint;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DEIGoalController.class)
class DEIGoalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DEIGoalService goalService;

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
    void shouldCreateGoalSuccessfully() throws Exception {
        CreateGoalRequest request = new CreateGoalRequest(
                "Increase Gender diversity", GoalDimension.GENDER, "Female", 20.0, 30.0, 2028, 10L);
        GoalResponse response = new GoalResponse(
                1L, "Increase Gender diversity", GoalDimension.GENDER, "Female", 20.0, 30.0, 2028, 10L, GoalStatus.ACTIVE, null, null);

        when(goalService.create(any(CreateGoalRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/goals")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.goalId").value(1))
                .andExpect(jsonPath("$.goalName").value("Increase Gender diversity"));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldUpdateGoalSuccessfully() throws Exception {
        UpdateGoalRequest request = new UpdateGoalRequest(
                "Increase Gender diversity updated", GoalDimension.GENDER, "Female", 20.0, 35.0, 2028, 10L, GoalStatus.ACTIVE);
        GoalResponse response = new GoalResponse(
                1L, "Increase Gender diversity updated", GoalDimension.GENDER, "Female", 20.0, 35.0, 2028, 10L, GoalStatus.ACTIVE, null, null);

        when(goalService.update(eq(1L), any(UpdateGoalRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/goals/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.goalName").value("Increase Gender diversity updated"));
    }

    @Test
    @WithMockUser(roles = "EXECUTIVE")
    void shouldSearchGoalsSuccessfully() throws Exception {
        GoalResponse response = new GoalResponse(
                1L, "Increase Gender diversity", GoalDimension.GENDER, "Female", 20.0, 30.0, 2028, 10L, GoalStatus.ACTIVE, null, null);

        when(goalService.search(eq(GoalDimension.GENDER), eq(GoalStatus.ACTIVE), eq(10L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/goals")
                        .param("dimension", "GENDER")
                        .param("status", "ACTIVE")
                        .param("ownerId", "10")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].goalId").value(1));
    }
}
