package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record PendingAssignment(UUID assignmentId, UUID groupId, String title, String submissionType, Instant dueAt,
                                boolean overdue, String currentSubmissionStatus, int attemptCount) {}
