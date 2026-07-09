package com.deiconnect.erg.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.erg.dto.MembershipResponse;
import com.deiconnect.erg.dto.UpdateMembershipRequest;
import com.deiconnect.erg.entity.ERG;
import com.deiconnect.erg.entity.ERGMembership;
import com.deiconnect.erg.enums.ErgStatus;
import com.deiconnect.erg.enums.MembershipRole;
import com.deiconnect.erg.enums.MembershipStatus;
import com.deiconnect.erg.mapper.ErgMembershipMapper;
import com.deiconnect.erg.repository.ErgMembershipRepository;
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
class ErgMembershipServiceTest {

    @Mock
    private ErgMembershipRepository membershipRepository;

    @Mock
    private ErgService ergService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ErgMembershipMapper membershipMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private ErgMembershipService service;

    @Test
    void shouldJoinErgSuccessfullyNewMembership() {
        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        ERG erg = new ERG();
        erg.setId(100L);
        erg.setStatus(ErgStatus.ACTIVE);

        when(ergService.findOrThrow(100L)).thenReturn(erg);
        when(membershipRepository.findByErg_IdAndEmployee_Id(100L, 1L)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(1L)).thenReturn(new User());

        ERGMembership saved = new ERGMembership();
        saved.setId(500L);
        when(membershipRepository.save(any(ERGMembership.class))).thenReturn(saved);

        MembershipResponse expected = new MembershipResponse(500L, 100L, 1L, "EMP001", MembershipRole.MEMBER, LocalDate.now(), MembershipStatus.ACTIVE, null);
        when(membershipMapper.toResponse(saved)).thenReturn(expected);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            MembershipResponse actual = service.join(100L);

            assertThat(actual).isEqualTo(expected);
            verify(ergService).recomputeMemberCount(100L);
            verify(auditLogWriter).record(1L, "JOIN_ERG", "ERGMembership", 500L);
        }
    }

    @Test
    void shouldThrowConflictWhenJoiningInactiveErg() {
        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        ERG erg = new ERG();
        erg.setId(100L);
        erg.setStatus(ErgStatus.INACTIVE);

        when(ergService.findOrThrow(100L)).thenReturn(erg);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            assertThatThrownBy(() -> service.join(100L))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining("Cannot join an inactive ERG");
        }
    }

    @Test
    void shouldLeaveErgSuccessfully() {
        ERGMembership membership = new ERGMembership();
        membership.setId(500L);
        membership.setStatus(MembershipStatus.ACTIVE);

        when(membershipRepository.findByErg_IdAndEmployee_Id(100L, 1L)).thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenReturn(membership);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(1L);

            service.leave(100L);

            assertThat(membership.getStatus()).isEqualTo(MembershipStatus.INACTIVE);
            verify(ergService).recomputeMemberCount(100L);
            verify(auditLogWriter).record(1L, "LEAVE_ERG", "ERGMembership", 500L);
        }
    }

    @Test
    void shouldListMemberships() {
        Pageable pageable = PageRequest.of(0, 10);
        ERGMembership membership = new ERGMembership();
        Page<ERGMembership> page = new PageImpl<>(List.of(membership));

        when(ergService.findOrThrow(100L)).thenReturn(new ERG());
        when(membershipRepository.findByErg_Id(100L, pageable)).thenReturn(page);

        service.list(100L, pageable);

        verify(membershipRepository).findByErg_Id(100L, pageable);
    }

    @Test
    void shouldUpdateMembershipSuccessfully() {
        UpdateMembershipRequest request = new UpdateMembershipRequest(MembershipRole.CHAPTER_LEAD, MembershipStatus.ACTIVE);

        ERG erg = new ERG();
        erg.setId(100L);

        ERGMembership membership = new ERGMembership();
        membership.setId(500L);
        membership.setErg(erg);
        membership.setRole(MembershipRole.MEMBER);

        when(membershipRepository.findById(500L)).thenReturn(Optional.of(membership));
        when(membershipRepository.save(membership)).thenReturn(membership);

        service.update(100L, 500L, request);

        assertThat(membership.getRole()).isEqualTo(MembershipRole.CHAPTER_LEAD);
        verify(ergService).recomputeMemberCount(100L);
        verify(auditLogWriter).record("UPDATE_MEMBERSHIP", "ERGMembership", 500L);
    }
}
