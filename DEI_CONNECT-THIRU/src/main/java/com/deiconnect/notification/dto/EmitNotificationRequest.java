package com.deiconnect.notification.dto;

import com.deiconnect.notification.enums.NotificationCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;


public record EmitNotificationRequest(

        @NotNull Long userId,

        @NotNull NotificationCategory category,

        @NotBlank @Size(max = 500) String message
) {
}
