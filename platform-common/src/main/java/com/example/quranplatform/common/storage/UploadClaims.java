package com.example.quranplatform.common.storage;

import java.time.Instant;

public record UploadClaims(String key, long maxBytes, Instant expiresAt) {}
