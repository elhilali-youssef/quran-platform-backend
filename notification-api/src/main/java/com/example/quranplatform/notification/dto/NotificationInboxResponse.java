package com.example.quranplatform.notification.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record NotificationInboxResponse(List<NotificationDto> content, int page, int size, long totalElements,
                                        int totalPages, boolean first, boolean last, long unreadCount) {
    public static NotificationInboxResponse of(Page<NotificationDto> page, long unreadCount) {
        return new NotificationInboxResponse(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages(), page.isFirst(), page.isLast(), unreadCount);
    }
}
