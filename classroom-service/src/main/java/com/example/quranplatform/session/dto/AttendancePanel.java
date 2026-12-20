package com.example.quranplatform.session.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AttendancePanel(boolean finalized, Instant finalizedAt, UUID finalizedBy, int totalStudents,
                              int markedCount, int unmarkedCount, String viewerStatus,
                              Map<String, Integer> counts, boolean rosterVisible) {}
