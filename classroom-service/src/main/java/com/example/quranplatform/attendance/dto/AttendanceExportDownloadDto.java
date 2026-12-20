package com.example.quranplatform.attendance.dto;

import java.util.UUID;

public record AttendanceExportDownloadDto(UUID exportId, String url, long expiresInSeconds, String contentType, String filename) {}
