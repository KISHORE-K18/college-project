package com.deiconnect.diversity.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.diversity.dto.DemographicProfileRequest;
import com.deiconnect.diversity.dto.DemographicProfileResponse;
import com.deiconnect.diversity.entity.DemographicProfile;
import com.deiconnect.diversity.mapper.DemographicProfileMapper;
import com.deiconnect.diversity.repository.DemographicProfileRepository;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.DeiUserPrincipal;
import com.deiconnect.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Owner-scoped management of self-ID data. There is deliberately NO endpoint exposing raw profiles
 * to managers/executives (guardrail E) — they only ever see {@code RepresentationSnapshot}
 * aggregates. Every access is audit-logged (guardrail D).
 */
@Service
@RequiredArgsConstructor
public class DemographicProfileService {

    private final DemographicProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final DemographicProfileMapper mapper;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public DemographicProfileResponse createOwn(DemographicProfileRequest request) {
        DeiUserPrincipal principal = SecurityUtils.requireCurrentPrincipal();
        if (profileRepository.existsByEmployee_Id(principal.getId())) {
            throw new ConflictException("A demographic profile already exists for this employee");
        }

        DemographicProfile profile = DemographicProfile.builder()
                .employee(userRepository.getReferenceById(principal.getId()))
                .employeeId(principal.getEmployeeId())
                .gender(request.gender())
                .ethnicity(request.ethnicity())
                .disability(request.disability())
                .veteranStatus(request.veteranStatus())
                .ageGroup(request.ageGroup())
                .sexualOrientation(request.sexualOrientation())
                .dataCollectedDate(request.dataCollectedDate() == null
                        ? LocalDate.now() : request.dataCollectedDate())
                .consentStatus(request.consentStatus())
                .build();

        profile = profileRepository.save(profile);
        auditLogWriter.record("CREATE_PROFILE", "DemographicProfile", profile.getId());
        return mapper.toResponse(profile);
    }

    @Transactional(readOnly = true)
    public DemographicProfileResponse getOwn() {
        DemographicProfile profile = loadOwn();
        auditLogWriter.record("VIEW_PROFILE", "DemographicProfile", profile.getId());
        return mapper.toResponse(profile);
    }

    @Transactional
    public DemographicProfileResponse updateOwn(DemographicProfileRequest request) {
        DemographicProfile profile = loadOwn();
        profile.setGender(request.gender());
        profile.setEthnicity(request.ethnicity());
        profile.setDisability(request.disability());
        profile.setVeteranStatus(request.veteranStatus());
        profile.setAgeGroup(request.ageGroup());
        profile.setSexualOrientation(request.sexualOrientation());
        if (request.dataCollectedDate() != null) {
            profile.setDataCollectedDate(request.dataCollectedDate());
        }
        profile.setConsentStatus(request.consentStatus());
        profile = profileRepository.save(profile);
        auditLogWriter.record("UPDATE_PROFILE", "DemographicProfile", profile.getId());
        return mapper.toResponse(profile);
    }

    private DemographicProfile loadOwn() {
        Long userId = SecurityUtils.getCurrentUserId();
        return profileRepository.findByEmployee_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No demographic profile found for the current user"));
    }
}
