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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates and serves anonymised representation metrics. Enforces:
 * <ul>
 *   <li><b>Guardrail C</b> — aggregation counts only {@code CONSENTED} profiles (in the queries).</li>
 *   <li><b>Guardrail A</b> — groups below the minimum group size are never persisted, and reads are
 *       re-checked via the mapper; publication of a sub-threshold snapshot is rejected (422).</li>
 *   <li><b>Guardrail D</b> — generation, reads, and publication are audit-logged.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class RepresentationSnapshotService {

    private final RepresentationSnapshotRepository snapshotRepository;
    private final DemographicProfileRepository profileRepository;
    private final RepresentationSnapshotMapper mapper;
    private final PrivacyProperties privacyProperties;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public GenerateSnapshotResult generate(GenerateSnapshotRequest request) {
        int minGroupSize = privacyProperties.getDefaultMinGroupSize();
        List<Object[]> rows = aggregate(request.dimension(), request.departmentId(), request.gradeId());

        long total = rows.stream().mapToLong(r -> ((Number) r[1]).longValue()).sum();

        List<RepresentationSnapshotResponse> produced = new ArrayList<>();
        int suppressedGroups = 0;

        for (Object[] row : rows) {
            String groupName = row[0] == null ? "Unknown" : String.valueOf(row[0]);
            long groupCount = ((Number) row[1]).longValue();

            // Guardrail A: do not persist (or expose) groups below the minimum size.
            if (groupCount < minGroupSize) {
                suppressedGroups++;
                continue;
            }

            double percentage = total == 0 ? 0.0 : round((groupCount * 100.0) / total);
            RepresentationSnapshot snapshot = RepresentationSnapshot.builder()
                    .snapshotDate(request.snapshotDate())
                    .departmentId(request.departmentId())
                    .gradeId(request.gradeId())
                    .dimension(request.dimension())
                    .groupName(groupName)
                    .count((int) groupCount)
                    .percentage(percentage)
                    .status(SnapshotStatus.DRAFT)
                    .build();
            snapshot = snapshotRepository.save(snapshot);
            produced.add(mapper.toResponse(snapshot, minGroupSize));
        }

        auditLogWriter.record("GENERATE_SNAPSHOT", "RepresentationSnapshot", null);
        return new GenerateSnapshotResult(request.dimension(), total, produced, suppressedGroups);
    }

    @Transactional(readOnly = true)
    public Page<RepresentationSnapshotResponse> search(DemographicDimension dimension,
                                                       Long departmentId,
                                                       Long gradeId,
                                                       SnapshotStatus status,
                                                       Pageable pageable) {
        int minGroupSize = privacyProperties.getDefaultMinGroupSize();
        auditLogWriter.record("VIEW_SNAPSHOTS", "RepresentationSnapshot", null);
        return snapshotRepository.search(dimension, departmentId, gradeId, status, pageable)
                .map(s -> mapper.toResponse(s, minGroupSize));
    }

    @Transactional(readOnly = true)
    public RepresentationSnapshotResponse getById(Long id) {
        int minGroupSize = privacyProperties.getDefaultMinGroupSize();
        RepresentationSnapshot snapshot = findOrThrow(id);
        auditLogWriter.record("VIEW_SNAPSHOT", "RepresentationSnapshot", snapshot.getId());
        return mapper.toResponse(snapshot, minGroupSize);
    }

    @Transactional
    public RepresentationSnapshotResponse publish(Long id) {
        int minGroupSize = privacyProperties.getDefaultMinGroupSize();
        RepresentationSnapshot snapshot = findOrThrow(id);

        // Guardrail A at publication: refuse to publish anything below the threshold.
        if (snapshot.getCount() == null || snapshot.getCount() < minGroupSize) {
            throw new PrivacyThresholdViolationException(
                    "Cannot publish a snapshot whose group size is below the minimum threshold");
        }
        snapshot.setStatus(SnapshotStatus.PUBLISHED);
        snapshot = snapshotRepository.save(snapshot);
        auditLogWriter.record("PUBLISH_SNAPSHOT", "RepresentationSnapshot", snapshot.getId());
        return mapper.toResponse(snapshot, minGroupSize);
    }

    // ------------------------------------------------------------------ helpers

    private List<Object[]> aggregate(DemographicDimension dimension, Long departmentId, Long gradeId) {
        return switch (dimension) {
            case GENDER -> profileRepository.aggregateByGender(departmentId, gradeId);
            case ETHNICITY -> profileRepository.aggregateByEthnicity(departmentId, gradeId);
            case DISABILITY -> profileRepository.aggregateByDisability(departmentId, gradeId);
            case VETERAN -> profileRepository.aggregateByVeteran(departmentId, gradeId);
        };
    }

    private RepresentationSnapshot findOrThrow(Long id) {
        return snapshotRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("RepresentationSnapshot", id));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
