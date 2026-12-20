package com.example.quranplatform.resource.dto;

import java.util.UUID;

public record DownloadDto(UUID resourceId, String url, String filename, long expiresInSeconds) {}
