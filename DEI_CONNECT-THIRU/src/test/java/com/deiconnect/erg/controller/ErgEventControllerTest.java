package com.deiconnect.erg.controller;

import com.deiconnect.erg.dto.CreateEventRequest;
import com.deiconnect.erg.dto.EventResponse;
import com.deiconnect.erg.dto.UpdateEventRequest;
import com.deiconnect.erg.enums.EventStatus;
import com.deiconnect.erg.enums.EventType;
import com.deiconnect.erg.service.ErgEventService;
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

import java.math.BigDecimal;
import java.time.LocalDate;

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

@WebMvcTest(ErgEventController.class)
class ErgEventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ErgEventService eventService;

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
    @WithMockUser(roles = "ERG_LEAD")
    void shouldCreateEventSuccessfully() throws Exception {
        CreateEventRequest request = new CreateEventRequest(
                "Pride Parade", EventType.COMMUNITY_ACTION, LocalDate.now(), 50, BigDecimal.valueOf(100.00));
        EventResponse response = new EventResponse(
                500L, 100L, "Pride Parade", EventType.COMMUNITY_ACTION, LocalDate.now(), 50, BigDecimal.valueOf(100.00), EventStatus.PLANNED, null, null);

        when(eventService.create(eq(100L), any(CreateEventRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/ergs/100/events")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.eventId").value(500))
                .andExpect(jsonPath("$.eventName").value("Pride Parade"));
    }

    @Test
    @WithMockUser(roles = "ERG_LEAD")
    void shouldUpdateEventSuccessfully() throws Exception {
        UpdateEventRequest request = new UpdateEventRequest(
                "Pride Parade updated", EventType.COMMUNITY_ACTION, LocalDate.now(), 60, BigDecimal.valueOf(150.00), EventStatus.COMPLETED);
        EventResponse response = new EventResponse(
                500L, 100L, "Pride Parade updated", EventType.COMMUNITY_ACTION, LocalDate.now(), 60, BigDecimal.valueOf(150.00), EventStatus.COMPLETED, null, null);

        when(eventService.update(eq(100L), eq(500L), any(UpdateEventRequest.class))).thenReturn(response);

        mockMvc.perform(put("/api/ergs/100/events/500")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventName").value("Pride Parade updated"));
    }

    @Test
    @WithMockUser(roles = "ERG_LEAD")
    void shouldDeleteEventSuccessfully() throws Exception {
        doNothing().when(eventService).delete(100L, 500L);

        mockMvc.perform(delete("/api/ergs/100/events/500")
                        .with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void shouldGetEventByIdSuccessfully() throws Exception {
        EventResponse response = new EventResponse(
                500L, 100L, "Pride Parade", EventType.COMMUNITY_ACTION, LocalDate.now(), 50, BigDecimal.valueOf(100.00), EventStatus.PLANNED, null, null);

        when(eventService.getById(100L, 500L)).thenReturn(response);

        mockMvc.perform(get("/api/ergs/100/events/500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(500));
    }
}
