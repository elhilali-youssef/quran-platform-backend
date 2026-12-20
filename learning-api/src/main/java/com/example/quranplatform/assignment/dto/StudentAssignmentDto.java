package com.example.quranplatform.assignment.dto;

public record StudentAssignmentDto(AssignmentDto assignment, SubmissionDto currentSubmission, int attemptCount,
                                   int maxAttempts, boolean open, boolean overdue) {}
