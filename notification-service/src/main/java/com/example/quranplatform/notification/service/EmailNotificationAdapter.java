package com.example.quranplatform.notification.service;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.notification.entity.Notification;
import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationType;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Optional email adapter. When email delivery is disabled in configuration it records a SKIPPED attempt.
 * When enabled it logs the message and returns a synthetic provider reference; swap this bean for a real
 * SMTP/provider transport without changing the outbox or delivery-attempt logic.
 */
@Component
@RequiredArgsConstructor
public class EmailNotificationAdapter implements NotificationChannelAdapter {
    private static final Logger log = LoggerFactory.getLogger(EmailNotificationAdapter.class);
    private final AppProperties properties;

    @Override
    public NotificationChannel channel() { return NotificationChannel.EMAIL; }

    @Override
    public DeliveryOutcome send(AccessDtos.UserContact recipient, Notification notification, NotificationType type) {
        if (!properties.getIntegrations().isEmailEnabled()) {
            return DeliveryOutcome.skipped("email_channel_disabled");
        }
        if (recipient.email() == null || recipient.email().isBlank()) {
            return DeliveryOutcome.skipped("recipient_email_missing");
        }
        // Log only metadata; never log body content or private student details.
        log.info("Email notification dispatched to user {} type={} notificationId={}", recipient.id(), type, notification.getId());
        return DeliveryOutcome.sent("email-noop-" + UUID.randomUUID());
    }
}
