package com.deiconnect.diversity.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.diversity.dto.DemographicProfileRequest;
import com.deiconnect.diversity.dto.DemographicProfileResponse;
import com.deiconnect.diversity.entity.DemographicProfile;
import com.deiconnect.diversity.enums.ConsentStatus;
import com.deiconnect.diversity.enums.DisclosureStatus;
import com.deiconnect.diversity.mapper.DemographicProfileMapper;
import com.deiconnect.diversity.repository.DemographicProfileRepository;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.DeiUserPrincipal;
import com.deiconnect.security.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemographicProfileServiceTest {

    @Mock
    private DemographicProfileRepository profileRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DemographicProfileMapper mapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private DemographicProfileService service;

    @Test
    void shouldCreateOwnProfileSuccessfully() {
        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        DemographicProfileRequest request = new DemographicProfileRequest(
                "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            when(profileRepository.existsByEmployee_Id(1L)).thenReturn(false);
            when(userRepository.getReferenceById(1L)).thenReturn(new User());

            DemographicProfile profile = new DemographicProfile();
            profile.setId(100L);
            when(profileRepository.save(any(DemographicProfile.class))).thenReturn(profile);

            DemographicProfileResponse expectedResponse = new DemographicProfileResponse(
                    100L, "EMP001", "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED, null, null);
            when(mapper.toResponse(profile)).thenReturn(expectedResponse);

            DemographicProfileResponse actualResponse = service.createOwn(request);

            assertThat(actualResponse).isEqualTo(expectedResponse);
            verify(auditLogWriter).record("CREATE_PROFILE", "DemographicProfile", 100L);
        }
    }

    @Test
    void shouldThrowConflictWhenProfileAlreadyExists() {
        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        DemographicProfileRequest request = new DemographicProfileRequest(
                "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);
            when(profileRepository.existsByEmployee_Id(1L)).thenReturn(true);

            assertThatThrownBy(() -> service.createOwn(request))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("A demographic profile already exists for this employee");
        }
    }

    @Test
    void shouldGetOwnProfileSuccessfully() {
        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(1L);

            DemographicProfile profile = new DemographicProfile();
            profile.setId(100L);
            when(profileRepository.findByEmployee_Id(1L)).thenReturn(Optional.of(profile));

            DemographicProfileResponse expectedResponse = new DemographicProfileResponse(
                    100L, "EMP001", "Male", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED, null, null);
            when(mapper.toResponse(profile)).thenReturn(expectedResponse);

            DemographicProfileResponse actualResponse = service.getOwn();

            assertThat(actualResponse).isEqualTo(expectedResponse);
            verify(auditLogWriter).record("VIEW_PROFILE", "DemographicProfile", 100L);
        }
    }

    @Test
    void shouldThrowResourceNotFoundWhenProfileMissing() {
        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(1L);
            when(profileRepository.findByEmployee_Id(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getOwn())
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("No demographic profile found for the current user");
        }
    }

    @Test
    void shouldUpdateOwnProfileSuccessfully() {
        DemographicProfileRequest request = new DemographicProfileRequest(
                "Female", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(1L);

            DemographicProfile profile = new DemographicProfile();
            profile.setId(100L);
            profile.setGender("Male");

            when(profileRepository.findByEmployee_Id(1L)).thenReturn(Optional.of(profile));
            when(profileRepository.save(profile)).thenReturn(profile);

            DemographicProfileResponse expectedResponse = new DemographicProfileResponse(
                    100L, "EMP001", "Female", "Asian", DisclosureStatus.DISCLOSED, "No", "30-39", DisclosureStatus.DISCLOSED, LocalDate.now(), ConsentStatus.CONSENTED, null, null);
            when(mapper.toResponse(profile)).thenReturn(expectedResponse);

            DemographicProfileResponse actualResponse = service.updateOwn(request);

            assertThat(actualResponse).isEqualTo(expectedResponse);
            assertThat(profile.getGender()).isEqualTo("Female");
            verify(auditLogWriter).record("UPDATE_PROFILE", "DemographicProfile", 100L);
        }
    }
}
