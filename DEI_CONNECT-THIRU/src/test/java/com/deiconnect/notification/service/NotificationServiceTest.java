package com.deiconnect.notification.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.notification.dto.EmitNotificationRequest;
import com.deiconnect.notification.dto.NotificationResponse;
import com.deiconnect.notification.entity.Notification;
import com.deiconnect.notification.enums.NotificationCategory;
import com.deiconnect.notification.enums.NotificationStatus;
import com.deiconnect.notification.mapper.NotificationMapper;
import com.deiconnect.notification.repository.NotificationRepository;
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

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationMapper notificationMapper;

    @Mock
    private AuditLogWriter auditLogWriter;

    @InjectMocks
    private NotificationService service;

    @Test
    void shouldEmitNotificationSuccessfully() {
        EmitNotificationRequest request = new EmitNotificationRequest(
                10L, NotificationCategory.GOAL, "Goal progress logged");

        when(userRepository.existsById(10L)).thenReturn(true);
        when(userRepository.getReferenceById(10L)).thenReturn(new User());

        Notification saved = new Notification();
        saved.setId(100L);
        when(notificationRepository.save(any(Notification.class))).thenReturn(saved);

        NotificationResponse expected = new NotificationResponse(
                100L, 10L, "Goal progress logged", NotificationCategory.GOAL, NotificationStatus.UNREAD, Instant.now());
        when(notificationMapper.toResponse(saved)).thenReturn(expected);

        NotificationResponse response = service.emit(request);

        assertThat(response).isEqualTo(expected);
        verify(auditLogWriter).record("EMIT_NOTIFICATION", "Notification", 100L);
    }

    @Test
    void shouldThrowNotFoundWhenEmittingToNonExistentUser() {
        EmitNotificationRequest request = new EmitNotificationRequest(
                10L, NotificationCategory.GOAL, "Goal progress logged");

        when(userRepository.existsById(10L)).thenReturn(false);

        assertThatThrownBy(() -> service.emit(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldListOwnNotifications() {
        Pageable pageable = PageRequest.of(0, 10);
        Notification notification = new Notification();
        Page<Notification> page = new PageImpl<>(List.of(notification));

        when(notificationRepository.findByUser_Id(10L, pageable)).thenReturn(page);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(10L);

            service.listOwn(null, pageable);

            verify(notificationRepository).findByUser_Id(10L, pageable);
        }
    }

    @Test
    void shouldMarkReadSuccessfully() {
        User user = new User();
        user.setId(10L);

        Notification notification = new Notification();
        notification.setId(100L);
        notification.setUser(user);
        notification.setStatus(NotificationStatus.UNREAD);

        when(notificationRepository.findById(100L)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(notification)).thenReturn(notification);

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(10L);

            service.markRead(100L);

            assertThat(notification.getStatus()).isEqualTo(NotificationStatus.READ);
            verify(notificationRepository).save(notification);
        }
    }

    @Test
    void shouldThrowForbiddenWhenAccessingOthersNotification() {
        User user = new User();
        user.setId(20L); // Belongs to user 20L

        Notification notification = new Notification();
        notification.setId(100L);
        notification.setUser(user);

        when(notificationRepository.findById(100L)).thenReturn(Optional.of(notification));

        try (MockedStatic<SecurityUtils> securityUtilsMock = Mockito.mockStatic(SecurityUtils.class)) {
            securityUtilsMock.when(SecurityUtils::getCurrentUserId).thenReturn(10L); // Current user is 10L

            assertThatThrownBy(() -> service.getOwn(100L))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("access your own notifications");
        }
    }
}
