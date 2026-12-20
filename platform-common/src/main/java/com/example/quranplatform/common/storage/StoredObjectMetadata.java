package com.example.quranplatform.common.storage;

public record StoredObjectMetadata(String key, long sizeBytes, String contentType, String checksumSha256) {
}
