package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.List;

public record VerseActivityPanel(boolean enabled, Instant deadline, boolean deadlinePassed, String viewerStatus,
                                 int submittedCount, int presentedCount, int pendingReviewCount,
                                 List<VerseActivityItem> items) {}
