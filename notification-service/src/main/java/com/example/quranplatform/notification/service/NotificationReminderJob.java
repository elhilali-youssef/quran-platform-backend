package com.example.quranplatform.notification.service;

import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.learning.client.LearningInternalClient;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Scans upcoming sessions, assignment due dates and verse-activity deadlines (through classroom-service
 * and learning-service internal APIs) and writes reminder events to notification-service's own outbox.
 * Idempotency keys make repeated runs safe.
 */
@Component
@RequiredArgsConstructor
public class NotificationReminderJob {
    private static final Logger log = LoggerFactory.getLogger(NotificationReminderJob.class);

    private final ClassroomInternalClient classroom;
    private final LearningInternalClient learning;
    private final OutboxService outboxService;
    private final AppProperties properties;

    @Scheduled(fixedDelayString = "${app.jobs.reminder-interval-ms:60000}")
    public void scheduled() {
        if (!properties.getJobs().isEnabled()) return;
        try {
            int created = dispatchDueReminders();
            if (created > 0) log.info("Reminder scan queued {} reminder event(s)", created);
        } catch (Exception e) {
            log.error("Reminder scan failed", e);
        }
    }

    @Transactional
    public int dispatchDueReminders() {
        Instant now = Instant.now();
        Instant until = now.plus(Duration.ofMinutes(properties.getJobs().getReminderLeadMinutes()));
        int created = 0;

        List<ClassroomDtos.SessionInternal> dueSessions = classroom.dueReminders(now, until);
        for (ClassroomDtos.SessionInternal s : dueSessions) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sessionId", s.id().toString());
            payload.put("groupId", s.groupId().toString());
            payload.put("topic", s.topic() == null ? "جلسة" : s.topic());
            payload.put("scheduledStartAt", s.scheduledStartAt().toString());
            payload.put("timezone", s.timezone());
            payload.put("meetUrl", s.meetUrl() == null ? "" : s.meetUrl());
            String key = "session-reminder:" + s.id() + ":" + s.scheduledStartAt();
            outboxService.record("SESSION", s.id().toString(), DomainEventType.SESSION_REMINDER.name(), payload, key);
            created++;
        }

        List<LearningDtos.AssignmentInternal> assignments = learning.dueAssignments(now, until);
        for (LearningDtos.AssignmentInternal a : assignments) {
            if (!"PUBLISHED".equals(a.status()) || a.dueAt() == null) continue;
            if (a.dueAt().isBefore(now) || a.dueAt().isAfter(until)) continue;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("assignmentId", a.id().toString());
            payload.put("groupId", a.groupId().toString());
            if (a.sessionId() != null) payload.put("sessionId", a.sessionId().toString());
            payload.put("title", a.title());
            payload.put("dueAt", a.dueAt().toString());
            String key = "assignment-due:" + a.id() + ":" + a.dueAt();
            outboxService.record("ASSIGNMENT", a.id().toString(), DomainEventType.ASSIGNMENT_DUE_REMINDER.name(), payload, key);
            created++;
        }

        List<ClassroomDtos.SessionInternal> verseSessions = classroom.dueVerseDeadlines(now, until);
        for (ClassroomDtos.SessionInternal s : verseSessions) {
            if (s.verseActivityDeadline() == null) continue;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sessionId", s.id().toString());
            payload.put("groupId", s.groupId().toString());
            payload.put("topic", s.topic() == null ? "جلسة" : s.topic());
            payload.put("deadline", s.verseActivityDeadline().toString());
            String key = "verse-deadline:" + s.id() + ":" + s.verseActivityDeadline();
            outboxService.record("SESSION", s.id().toString(), DomainEventType.VERSE_ACTIVITY_DEADLINE.name(), payload, key);
            created++;
        }
        return created;
    }
}
