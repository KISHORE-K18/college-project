package com.deiconnect.notification.service;

import com.deiconnect.common.audit.AuditLogWriter;
import com.deiconnect.common.exception.ForbiddenOperationException;
import com.deiconnect.common.exception.ResourceNotFoundException;
import com.deiconnect.iam.repository.UserRepository;
import com.deiconnect.notification.dto.EmitNotificationRequest;
import com.deiconnect.notification.dto.NotificationResponse;
import com.deiconnect.notification.entity.Notification;
import com.deiconnect.notification.enums.NotificationCategory;
import com.deiconnect.notification.enums.NotificationStatus;
import com.deiconnect.notification.mapper.NotificationMapper;
import com.deiconnect.notification.repository.NotificationRepository;
import com.deiconnect.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;


@Service
@RequiredArgsConstructor
public class NotificationService implements NotificationEmitter {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationMapper notificationMapper;
    private final AuditLogWriter auditLogWriter;

    

    @Override
    @Transactional
    public void emit(Long userId, NotificationCategory category, String message) {
        persist(userId, category, message);
    }

    
    @Transactional
    public NotificationResponse emit(EmitNotificationRequest request) {
        Notification notification = persist(request.userId(), request.category(), request.message());
        auditLogWriter.record("EMIT_NOTIFICATION", "Notification", notification.getId());
        return notificationMapper.toResponse(notification);
    }

    private Notification persist(Long userId, NotificationCategory category, String message) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("User", userId);
        }
        Notification notification = Notification.builder()
                .user(userRepository.getReferenceById(userId))
                .category(category)
                .message(message)
                .status(NotificationStatus.UNREAD)
                .createdDate(Instant.now())
                .build();
        return notificationRepository.save(notification);
    }

   

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listOwn(NotificationStatus status, Pageable pageable) {
        Long userId = SecurityUtils.getCurrentUserId();
        Page<Notification> page = (status == null)
                ? notificationRepository.findByUser_Id(userId, pageable)
                : notificationRepository.findByUser_IdAndStatus(userId, status, pageable);
        return page.map(notificationMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public NotificationResponse getOwn(Long id) {
        return notificationMapper.toResponse(loadOwned(id));
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByUser_IdAndStatus(
                SecurityUtils.getCurrentUserId(), NotificationStatus.UNREAD);
    }

    @Transactional
    public NotificationResponse markRead(Long id) {
        Notification notification = loadOwned(id);
        notification.setStatus(NotificationStatus.READ);
        return notificationMapper.toResponse(notificationRepository.save(notification));
    }

    @Transactional
    public NotificationResponse dismiss(Long id) {
        Notification notification = loadOwned(id);
        notification.setStatus(NotificationStatus.DISMISSED);
        return notificationMapper.toResponse(notificationRepository.save(notification));
    }

    @Transactional
    public int markAllRead() {
        return notificationRepository.markAllRead(SecurityUtils.getCurrentUserId());
    }

   

    private Notification loadOwned(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", id));
        if (!notification.getUser().getId().equals(SecurityUtils.getCurrentUserId())) {
            throw new ForbiddenOperationException("You may only access your own notifications");
        }
        return notification;
    }
}
