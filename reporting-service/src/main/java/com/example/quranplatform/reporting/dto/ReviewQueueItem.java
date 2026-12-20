package com.example.quranplatform.reporting.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewQueueItem(UUID submissionId, UUID assignmentId, String assignmentTitle, UUID groupId, UUID studentId,
                              int attemptNumber, String status, boolean late, Instant submittedAt) {}
