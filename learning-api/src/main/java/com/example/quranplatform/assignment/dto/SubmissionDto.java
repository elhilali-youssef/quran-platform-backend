package com.example.quranplatform.assignment.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SubmissionDto(UUID id, UUID assignmentId, UUID groupId, UUID studentId, int attemptNumber, boolean current,
                            String status, String textContent, UUID resourceId, UUID audioResourceId,
                            UUID recitationSubmissionId, String recitationStatus, boolean consentConfirmed,
                            Integer durationSeconds, String acknowledgementNote, boolean late, Instant submittedAt,
                            Instant lastReviewedAt, UUID lastReviewedBy, Integer score, String lastFeedback,
                            List<ReviewDto> reviews) {}
