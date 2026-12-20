package com.example.quranplatform.common.storage;

import java.io.InputStream;

public interface ObjectStorage {
    String type();
    void put(String key, byte[] content, String contentType);
    InputStream get(String key);
    StoredObjectMetadata head(String key);
    void delete(String key);
    String createUploadUrl(String key, String contentType, long maxBytes);
    String createDownloadUrl(String key, String filename, long ttlSeconds);
}
