package com.deiconnect.security;

import com.deiconnect.common.enums.Role;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("K9f3XzP7mQ2wL8cR5tY1uV6nB0aD4HsE");
        properties.setExpirationMs(3600000);
        tokenProvider = new JwtTokenProvider(properties);
    }

    @Test
    void shouldGenerateAndValidateToken() {
        String email = "test@example.com";
        Long userId = 123L;
        String employeeId = "EMP123";
        Role role = Role.EMPLOYEE;

        String token = tokenProvider.generateToken(userId, email, employeeId, role);
        assertThat(token).isNotBlank();

        boolean isValid = tokenProvider.validateToken(token);
        assertThat(isValid).isTrue();

        Claims claims = tokenProvider.parseClaims(token);
        assertThat(tokenProvider.getEmail(claims)).isEqualTo(email);
        assertThat(tokenProvider.getUserId(claims)).isEqualTo(userId);
        assertThat(tokenProvider.getEmployeeId(claims)).isEqualTo(employeeId);
        assertThat(tokenProvider.getRole(claims)).isEqualTo(role);
    }

    @Test
    void shouldReturnFalseForInvalidToken() {
        boolean isValid = tokenProvider.validateToken("invalid.token.here");
        assertThat(isValid).isFalse();
    }
}
