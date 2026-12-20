package com.example.quranplatform.notification.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.notification.dto.DeliveryAttemptDto;
import com.example.quranplatform.notification.dto.NotificationDto;
import com.example.quranplatform.notification.dto.PagedNotifications;
import com.example.quranplatform.notification.dto.PreferenceDto;
import com.example.quranplatform.notification.dto.PreferenceInput;
import com.example.quranplatform.notification.dto.PreferencesUpdateRequest;
import com.example.quranplatform.notification.entity.Notification;
import com.example.quranplatform.notification.entity.NotificationChannel;
import com.example.quranplatform.notification.entity.NotificationDeliveryAttempt;
import com.example.quranplatform.notification.entity.NotificationDeliveryStatus;
import com.example.quranplatform.notification.entity.NotificationPreference;
import com.example.quranplatform.notification.entity.NotificationType;
import com.example.quranplatform.notification.mapper.NotificationMapper;
import com.example.quranplatform.notification.repository.NotificationDeliveryAttemptRepository;
import com.example.quranplatform.notification.repository.NotificationPreferenceRepository;
import com.example.quranplatform.notification.repository.NotificationRepository;
import com.example.quranplatform.notification.service.NotificationChannelAdapter;
import com.example.quranplatform.notification.service.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationDeliveryAttemptRepository attemptRepository;
    private final List<NotificationChannelAdapter> adapters;
    private final AccessInternalClient accessClient;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final NotificationMapper notificationMapper;

    // ---- Inbox ----
    @Transactional(readOnly = true)
    public PagedNotifications list(CurrentUser actor, boolean unreadOnly, Pageable pageable) {
        Page<Notification> page = notificationRepository.findInbox(actor.id(), unreadOnly, pageable);
        long unread = notificationRepository.countByUserIdAndInAppVisibleTrueAndReadAtIsNull(actor.id());
        return new PagedNotifications(page.map(notificationMapper::toDto), unread);
    }

    @Transactional(readOnly = true)
    public long unreadCount(CurrentUser actor) {
        return notificationRepository.countByUserIdAndInAppVisibleTrueAndReadAtIsNull(actor.id());
    }

    @Transactional
    public NotificationDto markRead(CurrentUser actor, UUID notificationId) {
        Notification n = notificationRepository.findById(notificationId).orElseThrow(() -> ApiException.notFound("Notification"));
        if (!n.getUserId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You can only update your own notifications.");
        }
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
            n = notificationRepository.save(n);
        }
        return notificationMapper.toDto(n);
    }

    @Transactional
    public Map<String, Object> markAllRead(CurrentUser actor) {
        int updated = notificationRepository.markAllRead(actor.id(), Instant.now());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("markedRead", updated);
        result.put("unreadCount", notificationRepository.countByUserIdAndInAppVisibleTrueAndReadAtIsNull(actor.id()));
        return result;
    }

    // ---- Preferences ----
    @Transactional(readOnly = true)
    public List<PreferenceDto> getPreferences(CurrentUser actor) {
        Map<String, NotificationPreference> stored = new LinkedHashMap<>();
        for (NotificationPreference p : preferenceRepository.findByUserId(actor.id())) {
            stored.put(p.getNotificationType() + ":" + p.getChannel().name(), p);
        }
        List<PreferenceDto> result = new ArrayList<>();
        for (NotificationType type : NotificationType.values()) {
            for (NotificationChannel channel : NotificationChannel.values()) {
                NotificationPreference p = stored.get(type.name() + ":" + channel.name());
                if (p != null) {
                    result.add(new PreferenceDto(type.name(), channel.name(), p.isEnabled(), p.isConsentGiven()));
                } else {
                    result.add(new PreferenceDto(type.name(), channel.name(), defaultEnabled(channel), defaultConsent(channel)));
                }
            }
        }
        return result;
    }

    @Transactional
    public List<PreferenceDto> putPreferences(CurrentUser actor, PreferencesUpdateRequest req) {
        for (PreferenceInput in : req.preferences()) {
            if (in.channel() != NotificationChannel.IN_APP && in.enabled() && !in.consentGiven()) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED,
                        "consentGiven must be true to enable " + in.channel().name() + " notifications for " + in.notificationType().name() + ".");
            }
        }
        for (PreferenceInput in : req.preferences()) {
            NotificationPreference p = preferenceRepository
                    .findByUserIdAndNotificationTypeAndChannel(actor.id(), in.notificationType().name(), in.channel())
                    .orElseGet(() -> {
                        NotificationPreference fresh = new NotificationPreference();
                        fresh.setUserId(actor.id());
                        fresh.setNotificationType(in.notificationType().name());
                        fresh.setChannel(in.channel());
                        return fresh;
                    });
            boolean consent = in.channel() == NotificationChannel.IN_APP ? true : in.consentGiven();
            p.setEnabled(in.enabled());
            p.setConsentGiven(consent);
            preferenceRepository.save(p);
        }
        auditService.record(actor.id(), actor.keycloakSubject(), "NOTIFICATION_PREFERENCES_UPDATED", "USER", actor.id().toString(), null,
                Map.of("updatedCount", req.preferences().size()), null);
        return getPreferences(actor);
    }

    private boolean defaultEnabled(NotificationChannel channel) {
        return channel == NotificationChannel.IN_APP;
    }
    private boolean defaultConsent(NotificationChannel channel) {
        return channel == NotificationChannel.IN_APP;
    }

    // ---- Delivery (called by outbox handlers) ----

    /**
     * Creates an idempotent notification for a user and evaluates channel preferences. In-app is persisted directly.
     * External channels are attempted only when enabled with consent, and each attempt is recorded.
     *
     * @return true when all enabled external channels succeeded (or were skipped due to missing recipient contact),
     *         false when at least one configured external channel failed and should be retried by the outbox worker.
     */
    @Transactional
    public boolean notifyUser(UUID userId, NotificationType type, String title, String body,
                               Map<String, Object> data, String idempotencyKey) {
        var user = accessClient.getContact(userId);
        if (user == null || !user.active()) return true;
        String dedupeKey = truncate(idempotencyKey + ":" + userId, 255);
        Notification notification = notificationRepository.findByIdempotencyKey(dedupeKey).orElse(null);
        boolean created = false;
        if (notification == null) {
            boolean inApp = isEnabled(userId, type, NotificationChannel.IN_APP).enabled();
            notification = new Notification();
            notification.setUserId(userId);
            notification.setType(type.name());
            notification.setTitle(title == null ? "" : truncate(title, 250));
            notification.setBody(body == null ? "" : truncate(body, 2000));
            notification.setDataJson(toJson(data));
            notification.setIdempotencyKey(dedupeKey);
            notification.setInAppVisible(inApp);
            notification = notificationRepository.save(notification);
            created = true;
        }
        boolean allGood = true;
        for (NotificationChannelAdapter adapter : adapters) {
            NotificationChannel channel = adapter.channel();
            if (channel == NotificationChannel.IN_APP) continue;
            PreferenceState pref = isEnabled(userId, type, channel);
            if (!pref.enabled() || !pref.consent()) continue;
            if (attemptRepository.existsByNotificationIdAndChannelAndStatus(notification.getId(), channel, NotificationDeliveryStatus.SENT)) {
                continue;
            }
            Notification savedNotification = notification;
            NotificationChannelAdapter.DeliveryOutcome outcome;
            try {
                outcome = adapter.send(user, savedNotification, type);
            } catch (RuntimeException ex) {
                outcome = NotificationChannelAdapter.DeliveryOutcome.failed(ex.getMessage() == null ? "adapter_exception" : ex.getMessage());
            }
            long prior = attemptRepository.countByNotificationIdAndChannel(notification.getId(), channel);
            NotificationDeliveryAttempt attempt = new NotificationDeliveryAttempt();
            attempt.setNotificationId(notification.getId());
            attempt.setUserId(userId);
            attempt.setChannel(channel);
            attempt.setStatus(outcome.status());
            attempt.setAttemptNumber((int) prior + 1);
            attempt.setProviderReference(outcome.providerReference());
            attempt.setErrorMessage(outcome.errorMessage() == null ? null : truncate(outcome.errorMessage(), 1000));
            attemptRepository.save(attempt);
            if (outcome.retryable()) {
                allGood = false;
                log.warn("Notification delivery failed notificationId={} channel={} attempt={} reason={}",
                        notification.getId(), channel, attempt.getAttemptNumber(), outcome.errorMessage());
            }
        }
        if (!created) {
            log.debug("Notification already existed for key {} (created={})", dedupeKey, created);
        }
        return allGood;
    }

    private record PreferenceState(boolean enabled, boolean consent) {}

    private PreferenceState isEnabled(UUID userId, NotificationType type, NotificationChannel channel) {
        NotificationPreference p = preferenceRepository
                .findByUserIdAndNotificationTypeAndChannel(userId, type.name(), channel).orElse(null);
        if (p == null) return new PreferenceState(defaultEnabled(channel), defaultConsent(channel));
        return new PreferenceState(p.isEnabled(), p.isConsentGiven());
    }

    @Transactional(readOnly = true)
    public List<DeliveryAttemptDto> deliveryAttempts(UUID notificationId) {
        return attemptRepository.findByNotificationIdOrderByAttemptedAtAsc(notificationId).stream()
                .map(notificationMapper::toAttemptDto)
                .toList();
    }

    private String toJson(Map<String, Object> data) {
        try { return objectMapper.writeValueAsString(data == null ? Map.of() : data); }
        catch (JsonProcessingException e) { return "{}"; }
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
