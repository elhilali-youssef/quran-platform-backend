package com.example.quranplatform.common.storage;

import java.time.Instant;

public record DownloadClaims(String key, String filename, Instant expiresAt) {}
