package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.UUID;

public record AssignmentItem(UUID id, String title, String submissionType, Instant dueAt, boolean overdue,
                             String viewerSubmissionStatus, Integer viewerAttempts, int pendingReviewCount) {}
