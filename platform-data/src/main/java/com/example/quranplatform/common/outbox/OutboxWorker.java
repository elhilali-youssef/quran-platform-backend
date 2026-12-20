package com.example.quranplatform.common.outbox;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class OutboxWorker {
    private static final Logger log = LoggerFactory.getLogger(OutboxWorker.class);
    private static final int MAX_ATTEMPTS = 8;

    private final OutboxEventRepository repository;
    private final List<OutboxEventHandler> handlers;

    @Scheduled(fixedDelayString = "${app.jobs.outbox-interval-ms:2000}")
    @Transactional
    public void process() {
        List<OutboxEvent> due = repository.findDue(OutboxStatus.PENDING, Instant.now(), PageRequest.of(0, 50));
        for (OutboxEvent event : due) {
            event.setStatus(OutboxStatus.PROCESSING);
            boolean handled = false;
            try {
                for (OutboxEventHandler handler : handlers) {
                    if (handler.supports(event.getEventType())) {
                        handler.handle(event);
                        handled = true;
                    }
                }
                if (!handled) {
                    log.warn("No outbox handler for event type {} (event {})", event.getEventType(), event.getId());
                }
                event.setStatus(OutboxStatus.PROCESSED);
                event.setProcessedAt(Instant.now());
                event.setLastError(null);
            } catch (Exception ex) {
                int attempts = event.getAttempts() + 1;
                event.setAttempts(attempts);
                event.setLastError(truncate(ex.getMessage()));
                if (attempts >= MAX_ATTEMPTS) {
                    event.setStatus(OutboxStatus.FAILED);
                    log.error("Outbox event {} permanently failed after {} attempts", event.getId(), attempts, ex);
                } else {
                    event.setStatus(OutboxStatus.PENDING);
                    long backoffSeconds = (long) Math.min(3600, Math.pow(2, attempts - 1) * 5);
                    event.setAvailableAt(Instant.now().plus(Duration.ofSeconds(backoffSeconds)));
                    log.warn("Outbox event {} failed (attempt {}), retrying later", event.getId(), attempts, ex);
                }
            }
        }
    }

    private String truncate(String message) {
        if (message == null) return "Unknown error";
        return message.length() > 2000 ? message.substring(0, 2000) : message;
    }
}
