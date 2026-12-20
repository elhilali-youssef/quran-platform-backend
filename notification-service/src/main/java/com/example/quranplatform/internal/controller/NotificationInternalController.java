package com.example.quranplatform.internal.controller;

import io.swagger.v3.oas.annotations.Hidden;
import com.example.quranplatform.notification.client.NotificationDtos;
import com.example.quranplatform.notification.dto.NotificationEventRequest;
import com.example.quranplatform.notification.entity.NotificationDeliveryStatus;
import com.example.quranplatform.notification.repository.NotificationDeliveryAttemptRepository;
import com.example.quranplatform.notification.repository.NotificationRepository;
import com.example.quranplatform.notification.service.NotificationOutboxHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** Service-to-service APIs owned by notification-service. */
@Hidden
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class NotificationInternalController {
    private final NotificationOutboxHandler handler;
    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryAttemptRepository deliveryAttemptRepository;

    @PostMapping("/events")
    public Map<String, Object> ingest(@RequestBody NotificationEventRequest request) {
        String key = request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                ? "event:" + request.aggregateType() + ":" + request.aggregateId() + ":" + request.eventType()
                : request.idempotencyKey();
        handler.handleEvent(request.eventType(), request.payloadJson(), key);
        return Map.of("accepted", true);
    }

    @GetMapping("/stats/notifications")
    public NotificationDtos.NotificationStats stats() {
        Map<String, Long> deliveries = new LinkedHashMap<>();
        for (NotificationDeliveryStatus st : NotificationDeliveryStatus.values()) {
            deliveries.put(st.name(), deliveryAttemptRepository.countByStatus(st));
        }
        return new NotificationDtos.NotificationStats(notificationRepository.count(), deliveries);
    }
}
