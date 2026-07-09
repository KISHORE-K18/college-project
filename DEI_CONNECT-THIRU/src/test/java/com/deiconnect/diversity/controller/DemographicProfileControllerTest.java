package com.deiconnect.diversity.controller;

import com.deiconnect.diversity.dto.DemographicProfileRequest;
import com.deiconnect.diversity.dto.DemographicProfileResponse;
import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DisclosureStatus;
import com.deiconnect.diversity.service.DemographicProfileService;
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
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DemographicProfileController.class)
class DemographicProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DemographicProfileService service;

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
    void shouldCreateProfileSuccessfully() throws Exception {
        DemographicProfileRequest request = new DemographicProfileRequest(
                "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED);
        DemographicProfileResponse response = new DemographicProfileResponse(
                1L, "EMP001", "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED, null, null);

        when(service.createOwn(any(DemographicProfileRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/demographic-profiles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.profileId").value(1))
                .andExpect(jsonPath("$.gender").value("Male"));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldGetOwnProfileSuccessfully() throws Exception {
        DemographicProfileResponse response = new DemographicProfileResponse(
                1L, "EMP001", "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED, null, null);

        when(service.getOwn()).thenReturn(response);

        mockMvc.perform(get("/api/demographic-profiles/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(1))
                .andExpect(jsonPath("$.gender").value("Male"));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldUpdateOwnProfileSuccessfully() throws Exception {
        DemographicProfileRequest request = new DemographicProfileRequest(
                "Female", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED);
        DemographicProfileResponse response = new DemographicProfileResponse(
                1L, "EMP001", "Female", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED, null, null);

        when(service.updateOwn(any(DemographicProfileRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/demographic-profiles/me")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileId").value(1))
                .andExpect(jsonPath("$.gender").value("Female"));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldReturnBadRequestWhenConsentStatusIsNull() throws Exception {
        DemographicProfileRequest request = new DemographicProfileRequest(
                "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), null);

        mockMvc.perform(post("/api/demographic-profiles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
