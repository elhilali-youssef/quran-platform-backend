package com.example.quranplatform.common.outbox;

public interface OutboxEventHandler {
    boolean supports(String eventType);
    void handle(OutboxEvent event) throws Exception;
}
