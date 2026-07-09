package com.deiconnect.erg.controller;

import com.deiconnect.erg.dto.CreateErgRequest;
import com.deiconnect.erg.dto.ErgResponse;
import com.deiconnect.erg.dto.UpdateErgRequest;
import com.deiconnect.erg.enums.ErgFocus;
import com.deiconnect.erg.enums.ErgStatus;
import com.deiconnect.erg.service.ErgService;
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

@WebMvcTest(ErgController.class)
class ErgControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ErgService ergService;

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
    void shouldCreateErgSuccessfully() throws Exception {
        CreateErgRequest request = new CreateErgRequest(
                "Women in Tech", ErgFocus.GENDER, "Mission statement", 10L, 11L, LocalDate.now());
        ErgResponse response = new ErgResponse(
                1L, "Women in Tech", ErgFocus.GENDER, "Mission statement", 10L, 11L, 0, LocalDate.now(), ErgStatus.ACTIVE, null, null);

        when(ergService.create(any(CreateErgRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/ergs")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ergId").value(1))
                .andExpect(jsonPath("$.ergName").value("Women in Tech"));
    }

    @Test
    @WithMockUser(roles = "ERG_LEAD")
    void shouldUpdateErgSuccessfully() throws Exception {
        UpdateErgRequest request = new UpdateErgRequest(
                "Women in Tech updated", ErgFocus.GENDER, "New Mission", 10L, 11L, LocalDate.now(), ErgStatus.ACTIVE);
        ErgResponse response = new ErgResponse(
                1L, "Women in Tech updated", ErgFocus.GENDER, "New Mission", 10L, 11L, 0, LocalDate.now(), ErgStatus.ACTIVE, null, null);

        when(ergService.update(eq(1L), any(UpdateErgRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/ergs/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ergName").value("Women in Tech updated"));
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldSearchErgsSuccessfully() throws Exception {
        ErgResponse response = new ErgResponse(
                1L, "Women in Tech", ErgFocus.GENDER, "Mission statement", 10L, 11L, 0, LocalDate.now(), ErgStatus.ACTIVE, null, null);

        when(ergService.search(eq(ErgFocus.GENDER), eq(ErgStatus.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/ergs")
                        .param("focus", "GENDER")
                        .param("status", "ACTIVE")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].ergId").value(1));
    }
}
