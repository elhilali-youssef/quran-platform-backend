package com.example.quranplatform.common.storage;

public interface SignedTokenService {
    String createUploadToken(String key, long maxBytes, long ttlSeconds);
    String createDownloadToken(String key, String filename, long ttlSeconds);
    UploadClaims validateUploadToken(String token);
    DownloadClaims validateDownloadToken(String token);
}
