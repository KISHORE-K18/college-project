package com.deiconnect.survey.controller;

import com.deiconnect.security.JwtAuthenticationFilter;
import com.deiconnect.security.RestAccessDeniedHandler;
import com.deiconnect.security.RestAuthenticationEntryPoint;
import com.deiconnect.survey.dto.CreateSurveyRequest;
import com.deiconnect.survey.dto.SurveyResponse;
import com.deiconnect.survey.dto.UpdateSurveyRequest;
import com.deiconnect.survey.enums.SurveyStatus;
import com.deiconnect.survey.enums.SurveyType;
import com.deiconnect.survey.service.SurveyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SurveyController.class)
class SurveyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SurveyService surveyService;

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
    @WithMockUser(roles = "ADMIN")
    void shouldCreateSurveySuccessfully() throws Exception {
        CreateSurveyRequest request = new CreateSurveyRequest(
                "Annual Survey", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All", true, 5, List.of());
        SurveyResponse response = new SurveyResponse(
                1L, "Annual Survey", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All", true, 5, SurveyStatus.DRAFT, List.of());

        when(surveyService.create(any(CreateSurveyRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/surveys")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.surveyId").value(1))
                .andExpect(jsonPath("$.surveyName").value("Annual Survey"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldUpdateSurveySuccessfully() throws Exception {
        UpdateSurveyRequest request = new UpdateSurveyRequest(
                "Annual Survey updated", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All", true, 5);
        SurveyResponse response = new SurveyResponse(
                1L, "Annual Survey updated", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All", true, 5, SurveyStatus.DRAFT, List.of());

        when(surveyService.update(eq(1L), any(UpdateSurveyRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/surveys/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.surveyName").value("Annual Survey updated"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldDeleteSurveySuccessfully() throws Exception {
        doNothing().when(surveyService).delete(1L);

        mockMvc.perform(delete("/api/surveys/1")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldLaunchSurveySuccessfully() throws Exception {
        SurveyResponse response = new SurveyResponse(
                1L, "Annual Survey", SurveyType.ANNUAL, LocalDate.now(), LocalDate.now().plusDays(10), "All", true, 5, SurveyStatus.ACTIVE, List.of());

        when(surveyService.launch(1L)).thenReturn(response);

        mockMvc.perform(put("/api/surveys/1/launch")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }
}
