package com.example.quranplatform.gateway;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/** Static service routing table for /api/v1. Internal endpoints are never routed. */
@Component
@RequiredArgsConstructor
public class GatewayRouteResolver {
    private final GatewayProperties properties;

    private static final List<String> LEARNING_PREFIXES = List.of(
            "/api/v1/assignments", "/api/v1/submissions", "/api/v1/blackboards", "/api/v1/blackboard-pages",
            "/api/v1/courses", "/api/v1/course-modules", "/api/v1/lessons", "/api/v1/lesson-bookmarks",
            "/api/v1/lesson-notes", "/api/v1/quiz-attempts", "/api/v1/course-exports", "/api/v1/course-templates",
            "/api/v1/tajweed-rules", "/api/v1/corrections", "/api/v1/admin/tajweed-rules",
            "/api/v1/resources", "/api/v1/storage/local");

    private static final List<String> CLASSROOM_PREFIXES = List.of(
            "/api/v1/attendance", "/api/v1/absence-followups", "/api/v1/schedules", "/api/v1/verse-activities");

    private static final Pattern GROUP_CLASSROOM = Pattern.compile("^/api/v1/groups/[^/]+/(schedules|sessions|attendance|absence-followups)(/.*)?$");
    private static final Pattern GROUP_LEARNING = Pattern.compile("^/api/v1/groups/[^/]+/courses(/.*)?$");
    private static final Pattern SESSION_LEARNING = Pattern.compile("^/api/v1/sessions/[^/]+/(assignments|blackboards|corrections)(/.*)?$");

    public String resolve(String path) {
        if (path == null || !path.startsWith("/api/v1")) return null;
        GatewayProperties.Clients c = properties.getClients();

        if (path.equals("/api/v1/auth") || path.startsWith("/api/v1/auth/")) return c.getAccessUrl();
        if (path.equals("/api/v1/users/me")) return c.getAccessUrl();
        if (path.equals("/api/v1/users/me/quran") || path.startsWith("/api/v1/users/me/quran/")) return c.getQuranUrl();
        if (path.equals("/api/v1/users/me/notification-preferences") || path.startsWith("/api/v1/users/me/notification-preferences/")) {
            return c.getNotificationUrl();
        }
        if (path.equals("/api/v1/admin/users") || path.startsWith("/api/v1/admin/users/")) return c.getAccessUrl();
        if (path.equals("/api/v1/admin/quran") || path.startsWith("/api/v1/admin/quran/")) return c.getQuranUrl();
        if (path.equals("/api/v1/admin/audit-events") || path.startsWith("/api/v1/admin/outbox")
                || path.equals("/api/v1/admin/audit-event")) return c.getAdminUrl();

        if (path.equals("/api/v1/quran") || path.startsWith("/api/v1/quran/")) return c.getQuranUrl();
        if (path.equals("/api/v1/notifications") || path.startsWith("/api/v1/notifications/")) return c.getNotificationUrl();
        if (path.equals("/api/v1/reports") || path.startsWith("/api/v1/reports/")) return c.getReportingUrl();

        if (GROUP_CLASSROOM.matcher(path).matches()) return c.getClassroomUrl();
        if (GROUP_LEARNING.matcher(path).matches()) return c.getLearningUrl();
        if (path.equals("/api/v1/groups") || path.startsWith("/api/v1/groups/")) return c.getAccessUrl();

        if (SESSION_LEARNING.matcher(path).matches()) return c.getLearningUrl();
        if (path.equals("/api/v1/sessions") || path.startsWith("/api/v1/sessions/")) return c.getClassroomUrl();

        if (path.equals("/api/v1/students/me/verse-activities") || path.startsWith("/api/v1/students/me/verse-activities/")) {
            return c.getClassroomUrl();
        }
        if (path.equals("/api/v1/students/me/assignments") || path.startsWith("/api/v1/students/me/assignments/")
                || path.equals("/api/v1/students/me/corrections") || path.startsWith("/api/v1/students/me/corrections/")) {
            return c.getLearningUrl();
        }
        if (path.startsWith("/api/v1/students/")) {
            // /students/{id}/corrections belongs to learning-service
            return path.contains("/corrections") ? c.getLearningUrl() : null;
        }
        for (String prefix : LEARNING_PREFIXES) {
            if (path.equals(prefix) || path.startsWith(prefix + "/")) return c.getLearningUrl();
        }
        for (String prefix : CLASSROOM_PREFIXES) {
            if (path.equals(prefix) || path.startsWith(prefix + "/")) return c.getClassroomUrl();
        }
        return null;
    }
}
