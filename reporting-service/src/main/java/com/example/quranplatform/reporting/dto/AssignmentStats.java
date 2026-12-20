package com.example.quranplatform.reporting.dto;

public record AssignmentStats(int total, int notSubmitted, int submittedPendingReview, int changesRequested,
                              int reviewed, int overdue) {}
