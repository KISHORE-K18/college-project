package com.deiconnect.iam.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.enums.Role;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.iam.dto.AuthResponse;
import com.deiconnect.iam.dto.LoginRequest;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.security.DeiUserPrincipal;
import com.deiconnect.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private AuthService service;

    @Test
    void shouldLoginSuccessfully() {
        LoginRequest request = new LoginRequest("test@deiconnect.com", "password");

        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "test@deiconnect.com", "pass", Role.EMPLOYEE, true);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);

        User user = User.builder()
                .id(1L)
                .email("test@deiconnect.com")
                .employeeId("EMP001")
                .role(Role.EMPLOYEE)
                .name("John Doe")
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(tokenProvider.generateToken(1L, "test@deiconnect.com", "EMP001", Role.EMPLOYEE))
                .thenReturn("mocked_token");

        AuthResponse response = service.login(request);

        assertThat(response.token()).isEqualTo("mocked_token");
        assertThat(response.email()).isEqualTo("test@deiconnect.com");
        verify(auditLogWriter).record(1L, "LOGIN", "User", 1L);
    }

    @Test
    void shouldThrowResourceNotFoundWhenUserNotFoundInRepositoryAfterAuthentication() {
        LoginRequest request = new LoginRequest("test@deiconnect.com", "password");

        DeiUserPrincipal principal = new DeiUserPrincipal(1L, "EMP001", "test@deiconnect.com", "pass", Role.EMPLOYEE, true);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);

        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
