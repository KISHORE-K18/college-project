package com.deiconnect.iam.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ConflictException;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.iam.dto.AdminCreateUserRequest;
import com.deiconnect.iam.dto.AdminUpdateUserRequest;
import com.deiconnect.iam.dto.UpdateProfileRequest;
import com.deiconnect.iam.dto.UserResponse;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import com.deiconnect.iam.mapper.UserMapper;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private UserService service;

    @Test
    void shouldAdminCreateUserSuccessfully() {
        AdminCreateUserRequest request = new AdminCreateUserRequest(
                "EMP001", "John Doe", "john@example.com", "pass", Role.EMPLOYEE, 10L, null, 1L, UserStatus.ACTIVE);

        when(userRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(userRepository.existsByEmployeeId("EMP001")).thenReturn(false);
        when(passwordEncoder.encode("pass")).thenReturn("encoded_pass");

        User savedUser = new User();
        savedUser.setId(1L);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        UserResponse expectedResponse = new UserResponse(1L, "EMP001", "John Doe", "john@example.com", Role.EMPLOYEE, 10L, null, 1L, UserStatus.ACTIVE, null, null);
        when(userMapper.toResponse(savedUser)).thenReturn(expectedResponse);

        UserResponse response = service.adminCreate(request);

        assertThat(response).isEqualTo(expectedResponse);
        verify(auditLogWriter).record("ADMIN_CREATE_USER", "User", 1L);
    }

    @Test
    void shouldThrowConflictWhenAdminCreateWithDuplicateEmail() {
        AdminCreateUserRequest request = new AdminCreateUserRequest(
                "EMP001", "John Doe", "john@example.com", "pass", Role.EMPLOYEE, 10L, null, 1L, UserStatus.ACTIVE);

        when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.adminCreate(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Email already registered");
    }

    @Test
    void shouldGetCurrentProfileSuccessfully() {
        User user = new User();
        user.setId(1L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        UserResponse expectedResponse = new UserResponse(1L, "EMP001", "John Doe", "john@example.com", Role.EMPLOYEE, 10L, null, 1L, UserStatus.ACTIVE, null, null);
        when(userMapper.toResponse(user)).thenReturn(expectedResponse);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(1L);

            UserResponse response = service.getCurrentProfile();

            assertThat(response).isEqualTo(expectedResponse);
        }
    }

    @Test
    void shouldGetByIdSuccessfullyForAdminOnAnotherUser() {
        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "john@example.com", "pass", Role.ADMIN, true);
        User targetUser = new User();
        targetUser.setId(2L);

        when(userRepository.findById(2L)).thenReturn(Optional.of(targetUser));

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            service.getById(2L);

            verify(userRepository).findById(2L);
        }
    }

    @Test
    void shouldThrowForbiddenWhenEmployeeGetsAnotherUsersProfile() {
        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "john@example.com", "pass", Role.EMPLOYEE, true);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::requireCurrentPrincipal).thenReturn(principal);

            assertThatThrownBy(() -> service.getById(2L))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("access your own profile");
        }
    }

    @Test
    void shouldDeactivateUserSuccessfully() {
        User user = new User();
        user.setId(10L);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        service.deactivate(10L);

        assertThat(user.getStatus()).isEqualTo(UserStatus.INACTIVE);
        verify(auditLogWriter).record("ADMIN_DEACTIVATE_USER", "User", 10L);
    }
}
