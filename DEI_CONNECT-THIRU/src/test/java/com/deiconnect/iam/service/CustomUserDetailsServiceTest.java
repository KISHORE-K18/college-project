package com.deiconnect.iam.service;

import com.deiconnect.common.enums.Role;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import com.deiconnect.iam.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService service;

    @Test
    void shouldLoadUserByUsernameSuccessfully() {
        User user = User.builder()
                .id(1L)
                .email("test@deiconnect.com")
                .employeeId("EMP001")
                .passwordHash("pass")
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();

        when(userRepository.findByEmail("test@deiconnect.com")).thenReturn(Optional.of(user));

        UserDetails userDetails = service.loadUserByUsername("test@deiconnect.com");

        assertThat(userDetails.getUsername()).isEqualTo("test@deiconnect.com");
        assertThat(userDetails.isEnabled()).isTrue();
    }

    @Test
    void shouldThrowUsernameNotFoundWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@deiconnect.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("missing@deiconnect.com"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("No user with email");
    }
}
