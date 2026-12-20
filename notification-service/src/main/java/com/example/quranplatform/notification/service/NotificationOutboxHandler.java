package com.example.quranplatform.notification.service;

import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.outbox.OutboxEvent;
import com.example.quranplatform.common.outbox.OutboxEventHandler;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import com.example.quranplatform.notification.entity.NotificationType;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Translates domain events (local reminder outbox events and events relayed from other services'
 * outboxes) into per-user notifications. All cross-service data needed for recipient selection is
 * fetched through internal HTTP clients.
 */
@Component
@RequiredArgsConstructor
public class NotificationOutboxHandler implements OutboxEventHandler {
    private static final Logger log = LoggerFactory.getLogger(NotificationOutboxHandler.class);

    private final NotificationService notificationService;
    private final ClassroomInternalClient classroom;
    private final AccessInternalClient access;
    private final LearningInternalClient learning;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(String eventType) {
        try {
            NotificationType.valueOf(eventType);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Override
    public void handle(OutboxEvent event) {
        String baseKey = event.getIdempotencyKey() == null || event.getIdempotencyKey().isBlank()
                ? "outbox:" + event.getId() : event.getIdempotencyKey();
        handleEvent(event.getEventType(), event.getPayloadJson(), baseKey);
    }

    public void handleEvent(String eventType, String payloadJson, String baseKey) {
        NotificationType type;
        try {
            type = NotificationType.valueOf(eventType);
        } catch (IllegalArgumentException ex) {
            log.warn("Ignoring unknown notification event type {}", eventType);
            return;
        }
        Map<String, Object> payload = parse(payloadJson);
        String key = baseKey + ":" + eventType;
        List<UUID> recipients = new ArrayList<>();
        String title;
        String body;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("eventType", type.name());
        UUID groupId = uuid(payload.get("groupId"));
        if (groupId != null) data.put("groupId", groupId.toString());
        UUID sessionId = uuid(payload.get("sessionId"));
        if (sessionId != null) data.put("sessionId", sessionId.toString());

        switch (type) {
            case SESSION_CREATED, SESSION_PUBLISHED, SESSION_CHANGED, SESSION_POSTPONED, SESSION_CANCELLED,
                 MEET_LINK_CHANGED, SESSION_REMINDER, SESSION_SUMMARY_PUBLISHED -> {
                ClassroomDtos.SessionInternal session = findSession(sessionId);
                if (session == null) {
                    log.warn("Skipping notification for {} because session {} was not found", type, sessionId);
                    return;
                }
                LocalDate sessionDate = session.scheduledLocalDate();
                recipients.addAll(access.activeStudentIds(session.groupId(), sessionDate));
                recipients.addAll(access.activeResponsibleIds(session.groupId(), sessionDate));
                data.put("sessionId", session.id().toString());
                data.put("groupId", session.groupId().toString());
                String topic = session.topic() == null || session.topic().isBlank() ? "جلسة" : session.topic();
                String when = formatWhen(session.scheduledStartAt(), session.timezone());
                title = switch (type) {
                    case SESSION_CREATED -> "جلسة جديدة";
                    case SESSION_PUBLISHED -> "جلسة منشورة";
                    case SESSION_CHANGED -> "تحديث جلسة";
                    case SESSION_POSTPONED -> "تأجيل جلسة";
                    case SESSION_CANCELLED -> "إلغاء جلسة";
                    case MEET_LINK_CHANGED -> "تحديث رابط الاجتماع";
                    case SESSION_REMINDER -> "تذكير بجلسة قادمة";
                    case SESSION_SUMMARY_PUBLISHED -> "ملخص جلسة جديد";
                    default -> "تحديث جلسة";
                };
                body = switch (type) {
                    case SESSION_CREATED -> "تمت جدولة جلسة جديدة: " + topic + " في " + when + ".";
                    case SESSION_PUBLISHED -> "تم نشر جلسة: " + topic + " في " + when + ".";
                    case SESSION_CHANGED -> "تم تحديث تفاصيل جلسة: " + topic + ".";
                    case SESSION_POSTPONED -> "تم تغيير موعد جلسة: " + topic + " إلى " + when + ".";
                    case SESSION_CANCELLED -> "تم إلغاء جلسة: " + topic + ".";
                    case MEET_LINK_CHANGED -> "تم تحديث رابط الاجتماع لجلسة: " + topic + ".";
                    case SESSION_REMINDER -> "تذكير: لديك جلسة " + topic + " في " + when + ".";
                    case SESSION_SUMMARY_PUBLISHED -> "تم نشر ملخص جلسة: " + topic + ".";
                    default -> "تم تحديث جلسة: " + topic + ".";
                };
            }
            case COURSE_MATERIAL_PUBLISHED -> {
                if (groupId == null) {
                    log.warn("Skipping COURSE_MATERIAL_PUBLISHED notification without groupId");
                    return;
                }
                LocalDate today = LocalDate.now();
                recipients.addAll(access.activeStudentIds(groupId, today));
                recipients.addAll(access.activeResponsibleIds(groupId, today));
                String courseTitle = str(payload.get("courseTitle"));
                if (courseTitle == null || courseTitle.isBlank()) courseTitle = "محتوى تعليمي";
                if (payload.get("courseId") != null) data.put("courseId", payload.get("courseId").toString());
                if (payload.get("courseVersionId") != null) data.put("courseVersionId", payload.get("courseVersionId").toString());
                title = "محتوى تعليمي جديد";
                body = "تم نشر محتوى تعليمي جديد: " + courseTitle + ".";
            }
            case CORRECTION_PUBLISHED -> {
                UUID studentId = uuid(payload.get("studentId"));
                if (studentId == null) return;
                recipients.add(studentId);
                if (payload.get("correctionId") != null) data.put("correctionId", payload.get("correctionId").toString());
                title = "تصحيح جديد";
                body = "نُشر تصحيح جديد لتلاوتك. يرجى مراجعته والتدرب عليه.";
            }
            case ASSIGNMENT_CREATED -> {
                LocalDate date = LocalDate.now();
                ClassroomDtos.SessionInternal session = findSession(sessionId);
                if (session != null) date = session.scheduledLocalDate();
                UUID gid = groupId != null ? groupId : (session == null ? null : session.groupId());
                if (gid != null) recipients.addAll(access.activeStudentIds(gid, date));
                if (payload.get("assignmentId") != null) data.put("assignmentId", payload.get("assignmentId").toString());
                String assignmentTitle = str(payload.get("title"));
                title = "واجب جديد";
                body = "تم نشر واجب جديد: " + (assignmentTitle == null || assignmentTitle.isBlank() ? "واجب" : assignmentTitle) + ".";
            }
            case ASSIGNMENT_DUE_REMINDER -> {
                UUID assignmentId = uuid(payload.get("assignmentId"));
                if (assignmentId == null) return;
                LearningDtos.AssignmentInternal assignment = learning.findAssignment(assignmentId);
                if (assignment == null || !"PUBLISHED".equals(assignment.status())) return;
                LocalDate date = LocalDate.now();
                ClassroomDtos.SessionInternal session = findSession(assignment.sessionId());
                if (session != null) date = session.scheduledLocalDate();
                Set<UUID> students = new LinkedHashSet<>(access.activeStudentIds(assignment.groupId(), date));
                for (UUID studentId : students) {
                    if (learning.hasCurrentSubmission(assignmentId, studentId)) continue;
                    recipients.add(studentId);
                }
                data.put("assignmentId", assignmentId.toString());
                data.put("groupId", assignment.groupId().toString());
                if (assignment.sessionId() != null) data.put("sessionId", assignment.sessionId().toString());
                data.put("dueAt", assignment.dueAt() == null ? "" : assignment.dueAt().toString());
                title = "تذكير بموعد واجب";
                body = "يقترب موعد تسليم واجب: " + assignment.title() + ".";
            }
            case ABSENCE_FOLLOWUP_CREATED -> {
                if (groupId == null) return;
                LocalDate today = LocalDate.now();
                recipients.addAll(access.activeResponsibleIds(groupId, today));
                recipients.addAll(access.activeTeacherIds(groupId, today));
                if (payload.get("followupId") != null) data.put("followupId", payload.get("followupId").toString());
                title = "متابعة غياب جديدة";
                body = "تم إنشاء متابعة غياب لطالب في إحدى مجموعاتك. يرجى مراجعة قائمة المتابعات.";
            }
            case VERSE_ACTIVITY_DEADLINE -> {
                ClassroomDtos.SessionInternal session = findSession(sessionId);
                if (session == null) return;
                Set<UUID> students = new LinkedHashSet<>(access.activeStudentIds(session.groupId(), session.scheduledLocalDate()));
                Set<UUID> submitted = classroom.verseActivityStudentIds(session.id());
                for (UUID studentId : students) {
                    if (submitted.contains(studentId)) continue;
                    recipients.add(studentId);
                }
                data.put("sessionId", session.id().toString());
                data.put("groupId", session.groupId().toString());
                data.put("deadline", session.verseActivityDeadline() == null ? "" : session.verseActivityDeadline().toString());
                String topic = session.topic() == null || session.topic().isBlank() ? "جلسة" : session.topic();
                title = "تذكير بموعد نشاط آية";
                body = "يقترب الموعد النهائي لتسليم نشاط الآية للجلسة: " + topic + ".";
            }
            case MEMBERSHIP_CHANGED -> {
                UUID userId = uuid(payload.get("userId"));
                if (userId == null) return;
                recipients.add(userId);
                if (payload.get("role") != null) data.put("role", payload.get("role").toString());
                if (payload.get("change") != null) data.put("change", payload.get("change").toString());
                String groupName = str(payload.get("groupName"));
                title = "تحديث العضوية";
                body = "تم تحديث عضويتك في مجموعة " + (groupName == null || groupName.isBlank() ? "تعليمية" : groupName) + ".";
            }
            case ROLE_CHANGED -> {
                UUID userId = uuid(payload.get("userId"));
                if (userId == null) return;
                recipients.add(userId);
                title = "تحديث الدور";
                body = "تم تحديث صلاحيات دورك في المنصة.";
            }
            default -> {
                log.warn("Unhandled notification type {}", type);
                return;
            }
        }

        Set<UUID> unique = new LinkedHashSet<>(recipients);
        boolean allGood = true;
        for (UUID userId : unique) {
            if (userId == null) continue;
            try {
                boolean ok = notificationService.notifyUser(userId, type, title, body, data, key);
                allGood = allGood && ok;
            } catch (RuntimeException ex) {
                log.error("Failed to record notification for user {} type={}", userId, type, ex);
                allGood = false;
            }
        }
        if (!allGood) {
            throw new IllegalStateException("One or more notification deliveries failed transiently; outbox will retry. Type=" + type);
        }
    }

    private ClassroomDtos.SessionInternal findSession(UUID sessionId) {
        if (sessionId == null) return null;
        try {
            return classroom.requireSession(sessionId);
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return null;
            throw e;
        }
    }

    private String formatWhen(Instant instant, String timezone) {
        try {
            ZoneId zone = ZoneId.of(timezone == null ? "UTC" : timezone);
            return instant.atZone(zone).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " (" + zone.getId() + ")";
        } catch (Exception e) {
            return instant.toString();
        }
    }

    private Map<String, Object> parse(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
    private UUID uuid(Object value) {
        if (value == null) return null;
        try { return UUID.fromString(value.toString()); }
        catch (Exception e) { return null; }
    }
    private String str(Object value) {
        return value == null ? null : value.toString();
    }
}
