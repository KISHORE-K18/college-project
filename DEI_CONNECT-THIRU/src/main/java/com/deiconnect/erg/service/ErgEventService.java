package com.deiconnect.erg.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.erg.dto.CreateEventRequest;
import com.deiconnect.erg.dto.EventResponse;
import com.deiconnect.erg.dto.UpdateEventRequest;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.entity.ERGEvent;
import com.deiconnect.erg.enums.EventStatus;
import com.deiconnect.erg.mapper.ErgEventMapper;
import com.deiconnect.erg.repository.ErgEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
public class ErgEventService {

    private final ErgEventRepository eventRepository;
    private final ErgService ergService;
    private final ErgEventMapper eventMapper;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public EventResponse create(Long ergId, CreateEventRequest request) {
        ERG erg = ergService.requireManageableChapter(ergId);
        ERGEvent event = ERGEvent.builder()
                .erg(erg)
                .eventName(request.eventName())
                .eventType(request.eventType())
                .date(request.date())
                .attendeeCount(request.attendeeCount())
                .budgetSpent(request.budgetSpent())
                .status(EventStatus.PLANNED)
                .build();
        event = eventRepository.save(event);
        auditLogWriter.record("CREATE_EVENT", "ERGEvent", event.getId());
        return eventMapper.toResponse(event);
    }

    @Transactional
    public EventResponse update(Long ergId, Long eventId, UpdateEventRequest request) {
        ergService.requireManageableChapter(ergId);
        ERGEvent event = loadInErg(ergId, eventId);
        event.setEventName(request.eventName());
        event.setEventType(request.eventType());
        event.setDate(request.date());
        event.setAttendeeCount(request.attendeeCount());
        event.setBudgetSpent(request.budgetSpent());
        event.setStatus(request.status());
        event = eventRepository.save(event);
        auditLogWriter.record("UPDATE_EVENT", "ERGEvent", event.getId());
        return eventMapper.toResponse(event);
    }

    @Transactional
    public void delete(Long ergId, Long eventId) {
        ergService.requireManageableChapter(ergId);
        ERGEvent event = loadInErg(ergId, eventId);
        eventRepository.delete(event);
        auditLogWriter.record("DELETE_EVENT", "ERGEvent", eventId);
    }

    @Transactional(readOnly = true)
    public Page<EventResponse> list(Long ergId, Pageable pageable) {
        ergService.findOrThrow(ergId);
        return eventRepository.findByErg_Id(ergId, pageable).map(eventMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public EventResponse getById(Long ergId, Long eventId) {
        return eventMapper.toResponse(loadInErg(ergId, eventId));
    }

    private ERGEvent loadInErg(Long ergId, Long eventId) {
        ERGEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("ERGEvent", eventId));
        if (!event.getErg().getId().equals(ergId)) {
            throw new ForbiddenOperationException("Event does not belong to ERG " + ergId);
        }
        return event;
    }
}
