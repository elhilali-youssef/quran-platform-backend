package com.example.quranplatform.learning.client;

import com.example.quranplatform.common.api.ActorRef;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class LearningDtos {
    private LearningDtos() {}

    public record AssignmentInternal(UUID id, UUID groupId, UUID sessionId, String title, String submissionType,
                                     String status, Instant dueAt, boolean allowLateSubmissions, int maxAttempts,
                                     UUID courseLessonId, UUID tajweedRuleId, UUID editionId, Integer surahNumber,
                                     Integer ayahNumber, Instant createdAt, Instant updatedAt) {}

    public record CorrectionInternal(UUID id, UUID sessionId, UUID groupId, UUID studentId, UUID ayahId, UUID editionId,
                                     int surahNumber, int ayahNumber, UUID tajweedRuleId, String status,
                                     String observation, Instant createdAt, Instant publishedAt, Instant resolvedAt,
                                     Instant lastPracticeAt) {}

    public record PendingSubmissionInternal(UUID id, UUID assignmentId, String assignmentTitle, UUID groupId,
                                            UUID studentId, int attemptNumber, String status, boolean late,
                                            Instant submittedAt) {}

    public record CorrectionsQuery(List<UUID> groupIds, List<String> statuses) {}
    public record WorkspaceAssignmentsQuery(UUID sessionId, UUID viewerId, boolean teacherOrAdmin,
                                            boolean wasStudent, boolean activeStudent) {}
    public record WorkspaceAssignmentItem(UUID id, String title, String submissionType, Instant dueAt, boolean overdue,
                                          String viewerStatus, Integer attempts, int pendingReviews) {}
    public record WorkspaceAssignmentsPanel(int total, int pendingReview, int viewerNeedsAction,
                                            List<WorkspaceAssignmentItem> items) {}
    public record ResourceGroupQuery(ActorRef actor, UUID groupId) {}
    public record BlackboardSessionQuery(ActorRef actor, UUID sessionId) {}
    public record LearningStats(long availableResources, long coursesTotal) {}
}
