package com.example.quranplatform.notification.dto;

import org.springframework.data.domain.Page;

public record PagedNotifications(Page<NotificationDto> page, long unreadCount) {}
