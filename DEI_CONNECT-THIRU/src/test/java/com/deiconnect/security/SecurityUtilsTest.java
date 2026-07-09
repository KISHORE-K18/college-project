package com.deiconnect.security;

import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ForbiddenOperationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityUtilsTest {

    @BeforeEach
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void setMockAuthentication(DeiUserPrincipal principal) {
        if (principal == null) {
            SecurityContextHolder.clearContext();
            return;
        }
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void shouldReturnEmptyPrincipalWhenNotAuthenticated() {
        Optional<DeiUserPrincipal> principal = SecurityUtils.getCurrentPrincipal();
        assertThat(principal).isEmpty();
    }

    @Test
    void shouldReturnPrincipalWhenAuthenticated() {
        DeiUserPrincipal expected = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        setMockAuthentication(expected);

        Optional<DeiUserPrincipal> principal = SecurityUtils.getCurrentPrincipal();
        assertThat(principal).isPresent().contains(expected);
    }

    @Test
    void shouldRequireCurrentPrincipalSuccessfully() {
        DeiUserPrincipal expected = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        setMockAuthentication(expected);

        DeiUserPrincipal actual = SecurityUtils.requireCurrentPrincipal();
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void shouldThrowForbiddenWhenPrincipalRequiredButMissing() {
        assertThatThrownBy(SecurityUtils::requireCurrentPrincipal)
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("No authenticated user in context");
    }

    @Test
    void shouldGetCurrentUserId() {
        DeiUserPrincipal expected = new DeiUserPrincipal(42L, "EMP042", "test@test.com", "pass", Role.EMPLOYEE, true);
        setMockAuthentication(expected);

        Long userId = SecurityUtils.getCurrentUserId();
        assertThat(userId).isEqualTo(42L);
    }

    @Test
    void shouldReturnNullUserIdWhenNotAuthenticated() {
        Long userId = SecurityUtils.getCurrentUserId();
        assertThat(userId).isNull();
    }

    @Test
    void shouldGetCurrentRole() {
        DeiUserPrincipal expected = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.HR_BIZ_PARTNER, true);
        setMockAuthentication(expected);

        Role role = SecurityUtils.getCurrentRole();
        assertThat(role).isEqualTo(Role.HR_BIZ_PARTNER);
    }

    @Test
    void shouldReturnNullRoleWhenNotAuthenticated() {
        Role role = SecurityUtils.getCurrentRole();
        assertThat(role).isNull();
    }

    @Test
    void shouldCheckHasRoleSuccessfully() {
        DeiUserPrincipal expected = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.ADMIN, true);
        setMockAuthentication(expected);

        assertThat(SecurityUtils.hasRole(Role.ADMIN)).isTrue();
        assertThat(SecurityUtils.hasRole(Role.EMPLOYEE)).isFalse();
    }

    @Test
    void shouldRequireOwnershipOrRoleSuccessfully() {
        DeiUserPrincipal owner = new DeiUserPrincipal(1L, "EMP001", "test@test.com", "pass", Role.EMPLOYEE, true);
        setMockAuthentication(owner);

        // Scenario 1: User is owner
        SecurityUtils.requireOwnershipOrRole(1L, Role.ADMIN);

        // Scenario 2: User is not owner but has override role
        DeiUserPrincipal admin = new DeiUserPrincipal(2L, "EMP002", "admin@test.com", "pass", Role.ADMIN, true);
        setMockAuthentication(admin);
        SecurityUtils.requireOwnershipOrRole(1L, Role.ADMIN);
    }

    @Test
    void shouldThrowForbiddenWhenNotOwnerAndNoOverrideRole() {
        DeiUserPrincipal employee = new DeiUserPrincipal(2L, "EMP002", "emp@test.com", "pass", Role.EMPLOYEE, true);
        setMockAuthentication(employee);

        assertThatThrownBy(() -> SecurityUtils.requireOwnershipOrRole(1L, Role.ADMIN))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("You are not permitted to act on this record");
    }
}
