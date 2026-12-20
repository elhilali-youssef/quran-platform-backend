package com.example.quranplatform.notification.dto;

/** Domain event delivered from another service's outbox through the internal notification API. */
public record NotificationEventRequest(String eventType, String aggregateType, String aggregateId,
                                       String payloadJson, String idempotencyKey) {}
