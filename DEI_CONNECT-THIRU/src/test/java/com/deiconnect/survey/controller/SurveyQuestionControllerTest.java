package com.deiconnect.survey.controller;

import com.deiconnect.security.JwtAuthenticationFilter;
import com.deiconnect.security.RestAccessDeniedHandler;
import com.deiconnect.security.RestAuthenticationEntryPoint;
import com.deiconnect.survey.dto.CreateQuestionRequest;
import com.deiconnect.survey.dto.QuestionResponse;
import com.deiconnect.survey.dto.UpdateQuestionRequest;
import com.deiconnect.survey.enums.QuestionType;
import com.deiconnect.survey.enums.SurveyDimension;
import com.deiconnect.survey.service.SurveyQuestionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(SurveyQuestionController.class)
class SurveyQuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SurveyQuestionService questionService;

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
    void shouldListQuestionsSuccessfully() throws Exception {
        QuestionResponse response = new QuestionResponse(
                500L, 100L, "Do you feel included?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);

        when(questionService.listForSurvey(100L)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/surveys/100/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].questionId").value(500))
                .andExpect(jsonPath("$[0].questionText").value("Do you feel included?"));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldAddQuestionSuccessfully() throws Exception {
        CreateQuestionRequest request = new CreateQuestionRequest(
                "Do you feel included?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);
        QuestionResponse response = new QuestionResponse(
                500L, 100L, "Do you feel included?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);

        when(questionService.add(eq(100L), any(CreateQuestionRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/surveys/100/questions")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questionId").value(500));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldUpdateQuestionSuccessfully() throws Exception {
        UpdateQuestionRequest request = new UpdateQuestionRequest(
                "Do you feel included updated?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);
        QuestionResponse response = new QuestionResponse(
                500L, 100L, "Do you feel included updated?", QuestionType.LIKERT_SCALE, SurveyDimension.BELONGING, true, 1);

        when(questionService.update(eq(100L), eq(500L), any(UpdateQuestionRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/surveys/100/questions/500")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionText").value("Do you feel included updated?"));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldDeleteQuestionSuccessfully() throws Exception {
        doNothing().when(questionService).delete(100L, 500L);

        mockMvc.perform(delete("/api/surveys/100/questions/500")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }
}
