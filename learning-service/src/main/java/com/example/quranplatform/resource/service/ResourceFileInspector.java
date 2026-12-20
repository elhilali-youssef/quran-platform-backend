package com.example.quranplatform.resource.service;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;

/**
 * Lightweight, dependency-free signature inspection and allow-listing for private uploads.
 * In production this boundary should be backed by a real antivirus/content-disarm scanner.
 * Files that do not match an allowed signature are rejected and never made available.
 */
@Component
public class ResourceFileInspector {
    public static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/png", "image/jpeg", "image/webp",
            "audio/mpeg", "audio/mp4", "audio/ogg", "audio/wav", "audio/webm",
            "video/mp4", "video/webm",
            "text/plain",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    public String validateContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            throw ApiException.badRequest(ErrorCodes.UNSUPPORTED_MEDIA_TYPE, "contentType is required.");
        }
        String normalized = contentType.split(";")[0].trim().toLowerCase();
        if (!ALLOWED_CONTENT_TYPES.contains(normalized)) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCodes.UNSUPPORTED_MEDIA_TYPE,
                    "This file content type is not allowed. Allowed types: PDF, PNG/JPEG/WebP images, MP3/MP4/OGG/WAV/WebM audio, MP4/WebM video, plain text, PPTX and DOCX.");
        }
        return normalized;
    }

    public record Inspection(boolean accepted, String detail) {}

    public Inspection inspect(String contentType, byte[] headerPrefix) {
        if (headerPrefix == null || headerPrefix.length < 4) return new Inspection(false, "File is empty or too short to verify.");
        String ct = contentType == null ? "" : contentType.toLowerCase();
        boolean ok;
        switch (ct) {
            case "application/pdf" -> ok = startsWith(headerPrefix, "%PDF-".getBytes(StandardCharsets.US_ASCII));
            case "image/png" -> ok = startsWith(headerPrefix, new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
            case "image/jpeg" -> ok = startsWith(headerPrefix, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
            case "image/webp" -> ok = headerPrefix.length >= 12 && startsWith(headerPrefix, "RIFF".getBytes(StandardCharsets.US_ASCII))
                    && new String(headerPrefix, 8, 4, StandardCharsets.US_ASCII).equals("WEBP");
            case "audio/mpeg" -> ok = startsWith(headerPrefix, "ID3".getBytes(StandardCharsets.US_ASCII))
                    || ((headerPrefix[0] & 0xFF) == 0xFF && (headerPrefix[1] & 0xE0) == 0xE0);
            case "audio/mp4", "audio/webm", "video/mp4", "video/webm" -> ok = headerPrefix.length >= 12
                    && (new String(headerPrefix, 4, 4, StandardCharsets.US_ASCII).equals("ftyp")
                    || startsWith(headerPrefix, new byte[]{0x1A, 0x45, (byte) 0xDF, (byte) 0xA3}));
            case "audio/ogg" -> ok = startsWith(headerPrefix, "OggS".getBytes(StandardCharsets.US_ASCII));
            case "audio/wav" -> ok = headerPrefix.length >= 12 && startsWith(headerPrefix, "RIFF".getBytes(StandardCharsets.US_ASCII))
                    && new String(headerPrefix, 8, 4, StandardCharsets.US_ASCII).equals("WAVE");
            case "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                 "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
                    ok = startsWith(headerPrefix, new byte[]{'P', 'K', 0x03, 0x04});
            case "text/plain" -> {
                boolean hasNul = false;
                for (byte b : headerPrefix) if (b == 0) { hasNul = true; break; }
                ok = !hasNul;
            }
            default -> ok = false;
        }
        if (!ok) return new Inspection(false, "File content does not match the declared content type (" + contentType + ").");
        if (containsActiveMarkup(contentType, headerPrefix)) {
            return new Inspection(false, "Uploaded markup or script content is not allowed.");
        }
        return new Inspection(true, "Signature verified; no active markup detected in inspected content.");
    }

    private boolean containsActiveMarkup(String contentType, byte[] prefix) {
        String lower = new String(prefix, StandardCharsets.ISO_8859_1).toLowerCase();
        boolean markup = lower.contains("<script") || lower.contains("javascript:") || lower.contains("<iframe") || lower.contains("<html") || lower.contains("<svg");
        return markup && (contentType.startsWith("text/") || contentType.startsWith("image/"));
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        return Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }

    public static String safeFilename(String original) {
        String base = original == null ? "file" : original.replace("\\", "/");
        base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        if (base.isBlank() || base.equals(".") || base.equals("..")) base = "file";
        return base.length() > 120 ? base.substring(base.length() - 120) : base;
    }

    public static String extensionFor(String contentType) {
        return Map.ofEntries(
                Map.entry("application/pdf", ".pdf"), Map.entry("image/png", ".png"), Map.entry("image/jpeg", ".jpg"),
                Map.entry("image/webp", ".webp"), Map.entry("audio/mpeg", ".mp3"), Map.entry("audio/mp4", ".m4a"),
                Map.entry("audio/ogg", ".ogg"), Map.entry("audio/wav", ".wav"), Map.entry("audio/webm", ".webm"),
                Map.entry("video/mp4", ".mp4"), Map.entry("video/webm", ".webm"), Map.entry("text/plain", ".txt"),
                Map.entry("application/vnd.openxmlformats-officedocument.presentationml.presentation", ".pptx"),
                Map.entry("application/vnd.openxmlformats-officedocument.wordprocessingml.document", ".docx")
        ).getOrDefault(contentType, ".bin");
    }
}
