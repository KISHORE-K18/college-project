package com.deiconnect.notification.repository;

import com.deiconnect.common.enums.Role;
import com.deiconnect.iam.entity.User;
import com.deiconnect.iam.enums.UserStatus;
import com.deiconnect.notification.entity.Notification;
import com.deiconnect.notification.enums.NotificationCategory;
import com.deiconnect.notification.enums.NotificationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .employeeId("EMP001")
                .name("John Doe")
                .email("john@deiconnect.com")
                .passwordHash("hash")
                .role(Role.EMPLOYEE)
                .status(UserStatus.ACTIVE)
                .build();
        entityManager.persist(user);
    }

    @Test
    void shouldMarkAllNotificationsRead() {
        Notification n1 = Notification.builder()
                .user(user)
                .message("Message 1")
                .category(NotificationCategory.PROGRAM)
                .status(NotificationStatus.UNREAD)
                .createdDate(Instant.now())
                .build();

        Notification n2 = Notification.builder()
                .user(user)
                .message("Message 2")
                .category(NotificationCategory.GOAL)
                .status(NotificationStatus.UNREAD)
                .createdDate(Instant.now())
                .build();

        entityManager.persist(n1);
        entityManager.persist(n2);
        entityManager.flush();
        entityManager.clear();

        int markedCount = repository.markAllRead(user.getId());
        assertThat(markedCount).isEqualTo(2);

        Notification reloaded1 = entityManager.find(Notification.class, n1.getId());
        Notification reloaded2 = entityManager.find(Notification.class, n2.getId());

        assertThat(reloaded1.getStatus()).isEqualTo(NotificationStatus.READ);
        assertThat(reloaded2.getStatus()).isEqualTo(NotificationStatus.READ);
    }
}
