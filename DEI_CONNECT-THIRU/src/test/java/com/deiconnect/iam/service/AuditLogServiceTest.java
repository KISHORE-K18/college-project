package com.deiconnect.iam.service;

import com.deiconnect.iam.entity.AuditLog;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.mapper.AuditLogMapper;
import com.deiconnect.iam.repository.AuditLogRepository;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditLogMapper auditLogMapper;

    @InjectMocks
    private AuditLogService service;

    @Test
    void shouldRecordWithCurrentUserSuccessfully() {
        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(10L);
            when(userRepository.getReferenceById(10L)).thenReturn(new User());

            service.record("VIEW_PROFILE", "User", 1L);

            verify(auditLogRepository).save(any(AuditLog.class));
        }
    }

    @Test
    void shouldRecordWithSpecificUserSuccessfully() {
        when(userRepository.getReferenceById(20L)).thenReturn(new User());

        service.record(20L, "VIEW_PROFILE", "User", 1L);

        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    void shouldFindAuditLogsByFilters() {
        Pageable pageable = PageRequest.of(0, 10);
        AuditLog auditLog = new AuditLog();
        Page<AuditLog> page = new PageImpl<>(List.of(auditLog));

        when(auditLogRepository.findByUser_IdAndEntityType(10L, "User", pageable)).thenReturn(page);

        service.find(10L, "User", pageable);

        verify(auditLogRepository).findByUser_IdAndEntityType(10L, "User", pageable);
    }
}
