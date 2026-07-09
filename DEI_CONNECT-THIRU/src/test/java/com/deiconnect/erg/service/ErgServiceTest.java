package com.deiconnect.erg.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.erg.dto.CreateErgRequest;
import com.deiconnect.erg.dto.ErgResponse;
import com.deiconnect.erg.dto.UpdateErgRequest;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.enums.ErgFocus;
import com.deiconnect.erg.enums.ErgStatus;
import com.deiconnect.erg.enums.MembershipStatus;
import com.deiconnect.erg.mapper.ErgMapper;
import com.deiconnect.erg.repository.ErgMembershipRepository;
import com.deiconnect.erg.repository.ErgRepository;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ErgServiceTest {

    @Mock
    private ErgRepository ergRepository;

    @Mock
    private ErgMembershipRepository membershipRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ErgMapper ergMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private ErgService service;

    @Test
    void shouldCreateErgSuccessfully() {
        CreateErgRequest request = new CreateErgRequest(
                "Women in Tech", ErgFocus.GENDER, "Mission statement", 10L, 11L, LocalDate.now());

        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRepository.existsById(11L)).thenReturn(true);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());
        when(userRepository.getReferenceById(11L)).thenReturn(new User());

        ERG saved = new ERG();
        saved.setId(100L);
        when(ergRepository.save(any(ERG.class))).thenReturn(saved);

        ErgResponse expected = new ErgResponse(100L, "Women in Tech", ErgFocus.GENDER, "Mission statement", 11L, 10L, 0, LocalDate.now(), ErgStatus.ACTIVE, null, null);
        when(ergMapper.toResponse(saved)).thenReturn(expected);

        ErgResponse actual = service.create(request);

        assertThat(actual).isEqualTo(expected);
        verify(auditLogWriter).record("CREATE_ERG", "ERG", 100L);
    }

    @Test
    void shouldThrowNotFoundWhenCreateWithNonExistentLead() {
        CreateErgRequest request = new CreateErgRequest(
                "Women in Tech", ErgFocus.GENDER, "Mission statement", 10L, null, LocalDate.now());

        when(userRepository.existsById(10L)).thenReturn(false);

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User");
    }

    @Test
    void shouldUpdateErgSuccessfullyForDeiManager() {
        UpdateErgRequest request = new UpdateErgRequest(
                "Women in Tech updated", ErgFocus.GENDER, "New Mission", 10L, null, LocalDate.now(), ErgStatus.ACTIVE);

        ERG existing = new ERG();
        existing.setId(100L);
        when(ergRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());
        when(ergRepository.save(existing)).thenReturn(existing);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentRole).thenReturn(Role.DEI_MANAGER);

            service.update(100L, request);

            assertThat(existing.getErgName()).isEqualTo("Women in Tech updated");
            verify(auditLogWriter).record("UPDATE_ERG", "ERG", 100L);
        }
    }

    @Test
    void shouldThrowForbiddenWhenErgLeadUpdatesSomeoneElsesErg() {
        UpdateErgRequest request = new UpdateErgRequest(
                "Women in Tech updated", ErgFocus.GENDER, "New Mission", 10L, null, LocalDate.now(), ErgStatus.ACTIVE);

        User anotherLead = new User();
        anotherLead.setId(20L);

        ERG existing = new ERG();
        existing.setId(100L);
        existing.setErgLead(anotherLead);

        when(ergRepository.findById(100L)).thenReturn(Optional.of(existing));

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentRole).thenReturn(Role.ERG_LEAD);
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(10L); // Current user is 10L, lead of ERG is 20L

            assertThatThrownBy(() -> service.update(100L, request))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("You may only manage your own ERG chapter");
        }
    }

    @Test
    void shouldSearchErgs() {
        Pageable pageable = PageRequest.of(0, 10);
        ERG erg = new ERG();
        Page<ERG> page = new PageImpl<>(List.of(erg));

        when(ergRepository.search(ErgFocus.GENDER, ErgStatus.ACTIVE, pageable)).thenReturn(page);

        service.search(ErgFocus.GENDER, ErgStatus.ACTIVE, pageable);

        verify(ergRepository).search(ErgFocus.GENDER, ErgStatus.ACTIVE, pageable);
    }

    @Test
    void shouldRecomputeMemberCount() {
        ERG erg = new ERG();
        erg.setId(100L);
        when(ergRepository.findById(100L)).thenReturn(Optional.of(erg));
        when(membershipRepository.countByErg_IdAndStatus(100L, MembershipStatus.ACTIVE)).thenReturn(5);

        service.recomputeMemberCount(100L);

        assertThat(erg.getMemberCount()).isEqualTo(5);
        verify(ergRepository).save(erg);
    }
}
