package com.deiconnect.erg.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.erg.dto.CreateEventRequest;
import com.deiconnect.erg.dto.EventResponse;
import com.deiconnect.erg.dto.UpdateEventRequest;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.entity.ERGEvent;
import com.deiconnect.erg.enums.EventStatus;
import com.deiconnect.erg.enums.EventType;
import com.deiconnect.erg.service.ErgEventService;
import com.deiconnect.erg.service.ErgService;
import com.deiconnect.erg.repository.ErgEventRepository;
import com.deiconnect.erg.mapper.ErgEventMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ErgEventServiceTest {

    @Mock
    private ErgEventRepository eventRepository;

    @Mock
    private ErgService ergService;

    @Mock
    private ErgEventMapper eventMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private ErgEventService service;

    @Test
    void shouldCreateEventSuccessfully() {
        CreateEventRequest request = new CreateEventRequest(
                "Pride Parade", EventType.COMMUNITY_ACTION, LocalDate.now(), 50, BigDecimal.valueOf(100.00));

        ERG erg = new ERG();
        erg.setId(100L);
        when(ergService.requireManageableChapter(100L)).thenReturn(erg);

        ERGEvent saved = new ERGEvent();
        saved.setId(500L);
        when(eventRepository.save(any(ERGEvent.class))).thenReturn(saved);

        EventResponse expected = new EventResponse(500L, 100L, "Pride Parade", EventType.COMMUNITY_ACTION, LocalDate.now(), 50, BigDecimal.valueOf(100.00), EventStatus.PLANNED, null, null);
        when(eventMapper.toResponse(saved)).thenReturn(expected);

        EventResponse actual = service.create(100L, request);

        assertThat(actual).isEqualTo(expected);
        verify(auditLogWriter).record("CREATE_EVENT", "ERGEvent", 500L);
    }

    @Test
    void shouldUpdateEventSuccessfully() {
        UpdateEventRequest request = new UpdateEventRequest(
                "Pride Parade updated", EventType.COMMUNITY_ACTION, LocalDate.now(), 60, BigDecimal.valueOf(150.00), EventStatus.COMPLETED);

        ERG erg = new ERG();
        erg.setId(100L);

        ERGEvent existing = new ERGEvent();
        existing.setId(500L);
        existing.setErg(erg);

        when(ergService.requireManageableChapter(100L)).thenReturn(erg);
        when(eventRepository.findById(500L)).thenReturn(Optional.of(existing));
        when(eventRepository.save(existing)).thenReturn(existing);

        service.update(100L, 500L, request);

        assertThat(existing.getEventName()).isEqualTo("Pride Parade updated");
        verify(auditLogWriter).record("UPDATE_EVENT", "ERGEvent", 500L);
    }

    @Test
    void shouldThrowForbiddenWhenUpdatingEventOfDifferentErg() {
        UpdateEventRequest request = new UpdateEventRequest(
                "Pride Parade updated", EventType.COMMUNITY_ACTION, LocalDate.now(), 60, BigDecimal.valueOf(150.00), EventStatus.COMPLETED);

        ERG erg100 = new ERG();
        erg100.setId(100L);

        ERG erg200 = new ERG();
        erg200.setId(200L);

        ERGEvent existing = new ERGEvent();
        existing.setId(500L);
        existing.setErg(erg200);

        when(ergService.requireManageableChapter(100L)).thenReturn(erg100);
        when(eventRepository.findById(500L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.update(100L, 500L, request))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("Event does not belong to ERG 100");
    }

    @Test
    void shouldDeleteEventSuccessfully() {
        ERG erg = new ERG();
        erg.setId(100L);

        ERGEvent existing = new ERGEvent();
        existing.setId(500L);
        existing.setErg(erg);

        when(ergService.requireManageableChapter(100L)).thenReturn(erg);
        when(eventRepository.findById(500L)).thenReturn(Optional.of(existing));

        service.delete(100L, 500L);

        verify(eventRepository).delete(existing);
        verify(auditLogWriter).record("DELETE_EVENT", "ERGEvent", 500L);
    }

    @Test
    void shouldListEvents() {
        Pageable pageable = PageRequest.of(0, 10);
        ERGEvent event = new ERGEvent();
        Page<ERGEvent> page = new PageImpl<>(List.of(event));

        when(ergService.findOrThrow(100L)).thenReturn(new ERG());
        when(eventRepository.findByErg_Id(100L, pageable)).thenReturn(page);

        service.list(100L, pageable);

        verify(eventRepository).findByErg_Id(100L, pageable);
    }
}
