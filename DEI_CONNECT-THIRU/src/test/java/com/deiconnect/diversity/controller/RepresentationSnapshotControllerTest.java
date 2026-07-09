package com.deiconnect.diversity.controller;

import com.deiconnect.diversity.dto.GenerateSnapshotRequest;
import com.deiconnect.diversity.dto.GenerateSnapshotResult;
import com.deiconnect.diversity.dto.RepresentationSnapshotResponse;
import com.deiconnect.diversity.enums.DemographicDimension;
import com.deiconnect.diversity.enums.SnapshotStatus;
import com.deiconnect.diversity.service.RepresentationSnapshotService;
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
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RepresentationSnapshotController.class)
class RepresentationSnapshotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private RepresentationSnapshotService service;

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
    void shouldGenerateSnapshotSuccessfully() throws Exception {
        GenerateSnapshotRequest request = new GenerateSnapshotRequest(
                LocalDate.now(), 10L, 1L, DemographicDimension.GENDER);
        GenerateSnapshotResult result = new GenerateSnapshotResult(
                DemographicDimension.GENDER, 100L, List.of(), 0);

        when(service.generate(any(GenerateSnapshotRequest.class))).thenReturn(result);

        mockMvc.perform(post("/api/representation-snapshots/generate")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dimension").value("GENDER"))
                .andExpect(jsonPath("$.totalConsentedConsidered").value(100));
    }

    @Test
    @WithMockUser(roles = "EXECUTIVE")
    void shouldSearchSnapshotsSuccessfully() throws Exception {
        RepresentationSnapshotResponse response = new RepresentationSnapshotResponse(
                1L, LocalDate.now(), 10L, 1L, DemographicDimension.GENDER, "Male", 50, 50.0, SnapshotStatus.PUBLISHED, false);

        when(service.search(eq(DemographicDimension.GENDER), eq(10L), eq(1L), eq(SnapshotStatus.PUBLISHED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/representation-snapshots")
                        .param("dimension", "GENDER")
                        .param("departmentId", "10")
                        .param("gradeId", "1")
                        .param("status", "PUBLISHED")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].snapshotId").value(1))
                .andExpect(jsonPath("$.content[0].groupName").value("Male"));
    }

    @Test
    @WithMockUser(roles = "DEI_MANAGER")
    void shouldPublishSnapshotSuccessfully() throws Exception {
        RepresentationSnapshotResponse response = new RepresentationSnapshotResponse(
                1L, LocalDate.now(), 10L, 1L, DemographicDimension.GENDER, "Male", 50, 50.0, SnapshotStatus.PUBLISHED, false);

        when(service.publish(1L)).thenReturn(response);

        mockMvc.perform(put("/api/representation-snapshots/1/publish")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }
}
