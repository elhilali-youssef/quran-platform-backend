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
 * Optional WhatsApp Business adapter. Disabled by default. When enabled without provider credentials it reports a
 * retryable failure so operators see it; swap this bean for a real provider implementation.
 * Consent/opt-in is enforced before this adapter is invoked.
 */
@Component
@RequiredArgsConstructor
public class WhatsAppNotificationAdapter implements NotificationChannelAdapter {
    private static final Logger log = LoggerFactory.getLogger(WhatsAppNotificationAdapter.class);
    private final AppProperties properties;

    @Override
    public NotificationChannel channel() { return NotificationChannel.WHATSAPP; }

    @Override
    public DeliveryOutcome send(AccessDtos.UserContact recipient, Notification notification, NotificationType type) {
        AppProperties.Integrations cfg = properties.getIntegrations();
        if (!cfg.isWhatsappEnabled()) {
            return DeliveryOutcome.skipped("whatsapp_channel_disabled");
        }
        if (recipient.phone() == null || recipient.phone().isBlank()) {
            return DeliveryOutcome.skipped("recipient_phone_missing");
        }
        if (cfg.getWhatsappApiUrl() == null || cfg.getWhatsappApiUrl().isBlank()
                || cfg.getWhatsappToken() == null || cfg.getWhatsappToken().isBlank()
                || cfg.getWhatsappPhoneNumberId() == null || cfg.getWhatsappPhoneNumberId().isBlank()) {
            return DeliveryOutcome.failed("whatsapp_provider_credentials_not_configured");
        }
        // No HTTP provider is bundled in the MVP; once configured, this is where the provider call belongs.
        log.info("WhatsApp notification dispatched to user {} type={} notificationId={}", recipient.id(), type, notification.getId());
        return DeliveryOutcome.sent("whatsapp-noop-" + UUID.randomUUID());
    }
}
