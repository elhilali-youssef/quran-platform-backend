package com.example.quranplatform.common.outbox;

import java.util.UUID;

public interface OutboxService {
    UUID record(String aggregateType, String aggregateId, String eventType, Object payload, String idempotencyKey);
}
