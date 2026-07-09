package com.deiconnect.diversity.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.config.PrivacyProperties;
import com.deiconnect.common.exception.PrivacyThresholdViolationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.diversity.dto.GenerateSnapshotRequest;
import com.deiconnect.diversity.dto.GenerateSnapshotResult;
import com.deiconnect.diversity.dto.RepresentationSnapshotResponse;
import com.deiconnect.diversity.entity.RepresentationSnapshot;
import com.deiconnect.diversity.enums.DemographicDimension;
import com.deiconnect.diversity.enums.SnapshotStatus;
import com.deiconnect.diversity.mapper.RepresentationSnapshotMapper;
import com.deiconnect.diversity.repository.DemographicProfileRepository;
import com.deiconnect.diversity.repository.RepresentationSnapshotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RepresentationSnapshotServiceTest {

    @Mock
    private RepresentationSnapshotRepository snapshotRepository;

    @Mock
    private DemographicProfileRepository profileRepository;

    @Mock
    private RepresentationSnapshotMapper mapper;

    @Mock
    private PrivacyProperties privacyProperties;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private RepresentationSnapshotService service;

    @BeforeEach
    void setUp() {
        lenient().when(privacyProperties.getDefaultMinGroupSize()).thenReturn(5);
    }

    @Test
    void shouldGenerateSnapshotSuccessfullyWithSuppression() {
        GenerateSnapshotRequest request = new GenerateSnapshotRequest(
                LocalDate.now(), 10L, 1L, DemographicDimension.GENDER);

        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{"Male", 10});      // Above threshold (5)
        rows.add(new Object[]{"Female", 3});      // Below threshold (5) -> suppressed

        when(profileRepository.aggregateByGender(10L, 1L)).thenReturn(rows);

        RepresentationSnapshot savedSnapshot = new RepresentationSnapshot();
        savedSnapshot.setId(100L);
        savedSnapshot.setCount(10);
        savedSnapshot.setGroupName("Male");
        savedSnapshot.setDimension(DemographicDimension.GENDER);

        when(snapshotRepository.save(any(RepresentationSnapshot.class))).thenReturn(savedSnapshot);

        RepresentationSnapshotResponse maleResponse = new RepresentationSnapshotResponse(
                100L, request.snapshotDate(), 10L, 1L, DemographicDimension.GENDER, "Male", 10, 76.92, SnapshotStatus.DRAFT, false);
        when(mapper.toResponse(savedSnapshot, 5)).thenReturn(maleResponse);

        GenerateSnapshotResult result = service.generate(request);

        assertThat(result.dimension()).isEqualTo(DemographicDimension.GENDER);
        assertThat(result.totalConsentedConsidered()).isEqualTo(13);
        assertThat(result.snapshots()).hasSize(1);
        assertThat(result.snapshots().get(0).groupName()).isEqualTo("Male");
        assertThat(result.suppressedGroupCount()).isEqualTo(1);

        verify(snapshotRepository, times(1)).save(any(RepresentationSnapshot.class));
        verify(auditLogWriter).record("GENERATE_SNAPSHOT", "RepresentationSnapshot", null);
    }

    @Test
    void shouldSearchSnapshots() {
        Pageable pageable = PageRequest.of(0, 10);
        RepresentationSnapshot snapshot = new RepresentationSnapshot();
        snapshot.setId(100L);
        Page<RepresentationSnapshot> page = new PageImpl<>(List.of(snapshot));

        when(snapshotRepository.search(DemographicDimension.GENDER, 10L, 1L, SnapshotStatus.PUBLISHED, pageable))
                .thenReturn(page);

        RepresentationSnapshotResponse response = new RepresentationSnapshotResponse(
                100L, LocalDate.now(), 10L, 1L, DemographicDimension.GENDER, "Male", 10, 100.0, SnapshotStatus.PUBLISHED, false);
        when(mapper.toResponse(snapshot, 5)).thenReturn(response);

        Page<RepresentationSnapshotResponse> results = service.search(
                DemographicDimension.GENDER, 10L, 1L, SnapshotStatus.PUBLISHED, pageable);

        assertThat(results.getContent()).hasSize(1);
        assertThat(results.getContent().get(0).snapshotId()).isEqualTo(100L);
        verify(auditLogWriter).record("VIEW_SNAPSHOTS", "RepresentationSnapshot", null);
    }

    @Test
    void shouldGetSnapshotById() {
        RepresentationSnapshot snapshot = new RepresentationSnapshot();
        snapshot.setId(100L);
        when(snapshotRepository.findById(100L)).thenReturn(Optional.of(snapshot));

        RepresentationSnapshotResponse response = new RepresentationSnapshotResponse(
                100L, LocalDate.now(), 10L, 1L, DemographicDimension.GENDER, "Male", 10, 100.0, SnapshotStatus.DRAFT, false);
        when(mapper.toResponse(snapshot, 5)).thenReturn(response);

        RepresentationSnapshotResponse result = service.getById(100L);
        assertThat(result.snapshotId()).isEqualTo(100L);
        verify(auditLogWriter).record("VIEW_SNAPSHOT", "RepresentationSnapshot", 100L);
    }

    @Test
    void shouldThrowNotFoundWhenSnapshotMissing() {
        when(snapshotRepository.findById(100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(100L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldPublishSnapshotSuccessfully() {
        RepresentationSnapshot snapshot = new RepresentationSnapshot();
        snapshot.setId(100L);
        snapshot.setCount(10); // Above threshold (5)
        snapshot.setStatus(SnapshotStatus.DRAFT);

        when(snapshotRepository.findById(100L)).thenReturn(Optional.of(snapshot));
        when(snapshotRepository.save(snapshot)).thenReturn(snapshot);

        RepresentationSnapshotResponse response = new RepresentationSnapshotResponse(
                100L, LocalDate.now(), 10L, 1L, DemographicDimension.GENDER, "Male", 10, 100.0, SnapshotStatus.PUBLISHED, false);
        when(mapper.toResponse(snapshot, 5)).thenReturn(response);

        RepresentationSnapshotResponse result = service.publish(100L);
        assertThat(result.status()).isEqualTo(SnapshotStatus.PUBLISHED);
        verify(auditLogWriter).record("PUBLISH_SNAPSHOT", "RepresentationSnapshot", 100L);
    }

    @Test
    void shouldThrowPrivacyThresholdViolationOnPublishWhenBelowThreshold() {
        RepresentationSnapshot snapshot = new RepresentationSnapshot();
        snapshot.setId(100L);
        snapshot.setCount(3); // Below threshold (5)
        snapshot.setStatus(SnapshotStatus.DRAFT);

        when(snapshotRepository.findById(100L)).thenReturn(Optional.of(snapshot));

        assertThatThrownBy(() -> service.publish(100L))
                .isInstanceOf(PrivacyThresholdViolationException.class)
                .hasMessageContaining("Cannot publish a snapshot whose group size is below the minimum threshold");
    }
}
