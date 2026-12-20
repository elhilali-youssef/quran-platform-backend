package com.example.quranplatform.common.events;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.outbox.OutboxEvent;
import com.example.quranplatform.common.outbox.OutboxEventHandler;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Relays domain events produced by a service-local outbox to notification-service over the internal HTTP API.
 * Delivery is at-least-once; notification-service is idempotent by event idempotency key + recipient.
 * Disabled inside notification-service itself (which consumes local reminder events directly).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.clients.events-relay-enabled", havingValue = "true", matchIfMissing = true)
public class NotificationEventRelay implements OutboxEventHandler {
    private static final Logger log = LoggerFactory.getLogger(NotificationEventRelay.class);

    private final InternalClient http;
    private final AppProperties properties;

    @Override
    public boolean supports(String eventType) {
        if (eventType == null) return false;
        try {
            DomainEventType.valueOf(eventType);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @Override
    public void handle(OutboxEvent event) {
        String baseUrl = properties.getClients().getNotificationUrl();
        String idempotencyKey = event.getIdempotencyKey() == null || event.getIdempotencyKey().isBlank()
                ? "outbox:" + event.getId() : event.getIdempotencyKey();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("eventType", event.getEventType());
        body.put("aggregateType", event.getAggregateType());
        body.put("aggregateId", event.getAggregateId());
        body.put("payloadJson", event.getPayloadJson());
        body.put("idempotencyKey", idempotencyKey);
        try {
            JsonNode response = http.post(baseUrl, "/internal/v1/events", body, JsonNode.class);
            log.debug("Relayed outbox event {} ({}) to notification-service: {}", event.getId(), event.getEventType(), response);
        } catch (RuntimeException e) {
            log.warn("Failed to relay outbox event {} ({}) to notification-service: {}", event.getId(), event.getEventType(), e.getMessage());
            throw e;
        }
    }
}
