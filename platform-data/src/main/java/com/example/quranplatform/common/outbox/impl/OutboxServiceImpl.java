package com.example.quranplatform.common.outbox.impl;

import com.example.quranplatform.common.outbox.OutboxEvent;
import com.example.quranplatform.common.outbox.OutboxEventRepository;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.outbox.OutboxStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxServiceImpl implements OutboxService {
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    /**
     * Records a domain event in the same transaction as the business change.
     * Duplicate idempotency keys are ignored safely.
     */
    @Transactional
    public UUID record(String aggregateType, String aggregateId, String eventType, Object payload, String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey).map(OutboxEvent::getId).orElseGet(() -> {
            OutboxEvent event = new OutboxEvent();
            event.setAggregateType(aggregateType);
            event.setAggregateId(aggregateId);
            event.setEventType(eventType);
            event.setPayloadJson(toJson(payload));
            event.setIdempotencyKey(idempotencyKey);
            event.setAvailableAt(Instant.now());
            event.setStatus(OutboxStatus.PENDING);
            return repository.save(event).getId();
        });
    }

    private String toJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload == null ? java.util.Map.of() : payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unable to serialize outbox payload", e);
        }
    }
}
