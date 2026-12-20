package com.example.quranplatform.common.storage;

import com.example.quranplatform.common.config.AppProperties;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HexFormat;

public class LocalObjectStorage implements ObjectStorage {
    private final Path root;
    private final AppProperties properties;
    private final SignedTokenService tokens;

    public LocalObjectStorage(AppProperties properties, SignedTokenService tokens) {
        this.properties = properties;
        this.tokens = tokens;
        this.root = Paths.get(properties.getStorage().getLocalPath()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create local storage directory " + root, e);
        }
    }

    private Path resolve(String key) {
        Path p = root.resolve(key).normalize();
        if (!p.startsWith(root)) throw new IllegalArgumentException("Invalid object key");
        return p;
    }

    @Override public String type() { return "local"; }

    @Override
    public void put(String key, byte[] content, String contentType) {
        try {
            Path path = resolve(key);
            Files.createDirectories(path.getParent());
            Files.write(path, content);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to store object", e);
        }
    }

    @Override
    public InputStream get(String key) {
        try {
            return Files.newInputStream(resolve(key));
        } catch (IOException e) {
            throw new IllegalStateException("Object not found: " + key, e);
        }
    }

    @Override
    public StoredObjectMetadata head(String key) {
        Path path = resolve(key);
        if (!Files.exists(path)) return null;
        try {
            byte[] bytes = Files.readAllBytes(path);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return new StoredObjectMetadata(key, bytes.length, Files.probeContentType(path), HexFormat.of().formatHex(md.digest(bytes)));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to inspect object", e);
        }
    }

    @Override
    public void delete(String key) {
        try { Files.deleteIfExists(resolve(key)); } catch (IOException ignored) {}
    }

    @Override
    public String createUploadUrl(String key, String contentType, long maxBytes) {
        String token = tokens.createUploadToken(key, maxBytes, properties.getSecurity().getUploadTokenTtlSeconds());
        return "/api/v1/storage/local/upload?token=" + token;
    }

    @Override
    public String createDownloadUrl(String key, String filename, long ttlSeconds) {
        String token = tokens.createDownloadToken(key, filename, ttlSeconds);
        return "/api/v1/storage/local/download?token=" + token;
    }
}
