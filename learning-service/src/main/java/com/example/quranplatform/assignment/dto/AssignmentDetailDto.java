package com.example.quranplatform.assignment.dto;

import java.util.List;

public record AssignmentDetailDto(AssignmentDto assignment, boolean canReview, boolean canSubmit,
                                  int maxAttempts, SubmissionDto currentSubmission, List<SubmissionDto> submissions) {}
