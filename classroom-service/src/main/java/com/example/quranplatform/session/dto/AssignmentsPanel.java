package com.example.quranplatform.session.dto;

import java.util.List;

public record AssignmentsPanel(int total, int pendingReview, int viewerNeedsAction, List<AssignmentItem> items) {}
