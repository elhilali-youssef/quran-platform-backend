package com.example.quranplatform.course.dto;

import java.util.UUID;

public record ExportDownloadDto(UUID jobId, String url, long expiresInSeconds, String contentType) {}
