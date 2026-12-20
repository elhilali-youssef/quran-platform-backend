package com.example.quranplatform.common.audit.impl;

import com.example.quranplatform.common.audit.AuditEvent;
import com.example.quranplatform.common.audit.AuditEventRepository;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.util.CorrelationIdFilter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {
    private final AuditEventRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void record(UUID actorId, String actorSubject, String action, String targetType, String targetId,
                       Object before, Object after, String reason) {
        AuditEvent event = new AuditEvent();
        event.setActorId(actorId);
        event.setActorSubject(actorSubject);
        event.setAction(action);
        event.setTargetType(targetType);
        event.setTargetId(targetId);
        event.setBeforeJson(toJson(before));
        event.setAfterJson(toJson(after));
        event.setReason(reason);
        event.setCorrelationId(MDC.get(CorrelationIdFilter.MDC_KEY));
        event.setIpAddress(currentIp());
        repository.save(event);
    }

    private String toJson(Object value) {
        if (value == null) return null;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            return "{\"unserializable\":true}";
        }
    }

    private String currentIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            String forwarded = req.getHeader("X-Forwarded-For");
            return forwarded != null && !forwarded.isBlank() ? forwarded.substring(0, Math.min(100, forwarded.length())) : req.getRemoteAddr();
        }
        return null;
    }
}
