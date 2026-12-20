package com.example.quranplatform.common.audit;

import java.util.UUID;

public interface AuditService {
    void record(UUID actorId, String actorSubject, String action, String targetType, String targetId, Object before, Object after, String reason);
}
