package com.deiconnect.notification.service;

import com.deiconnect.notification.enums.NotificationCategory;


public interface NotificationEmitter {

   
    void emit(Long userId, NotificationCategory category, String message);
}
