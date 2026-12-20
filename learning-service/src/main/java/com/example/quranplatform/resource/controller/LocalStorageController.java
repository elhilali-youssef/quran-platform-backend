package com.example.quranplatform.resource.controller;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.storage.DownloadClaims;
import com.example.quranplatform.common.storage.LocalObjectStorage;
import com.example.quranplatform.common.storage.SignedTokenService;
import com.example.quranplatform.common.storage.StoredObjectMetadata;
import com.example.quranplatform.common.storage.UploadClaims;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/storage/local")
@RequiredArgsConstructor
@Tag(name = "Local storage tokens")
public class LocalStorageController {
    private final SignedTokenService tokens;
    private final LocalObjectStorage localObjectStorage;
    private final AppProperties properties;

    @PutMapping("/upload")
    public ResponseEntity<Void> upload(@RequestParam String token, HttpServletRequest request) {
        if (!"local".equals(localObjectStorage.type())) {
            throw ApiException.notFound("Local storage endpoint");
        }
        UploadClaims claims = tokens.validateUploadToken(token);
        long max = Math.min(claims.maxBytes(), properties.getStorage().getMaxUploadBytes());
        try {
            byte[] body = request.getInputStream().readNBytes((int) max + 1);
            if (body.length > max) {
                throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, ErrorCodes.VALIDATION_FAILED, "Upload exceeds the allowed size.");
            }
            localObjectStorage.put(claims.key(), body, request.getContentType() == null ? MediaType.APPLICATION_OCTET_STREAM_VALUE : request.getContentType());
            return ResponseEntity.noContent().build();
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Upload failed", e);
        }
    }

    @GetMapping("/download")
    public ResponseEntity<InputStreamResource> download(@RequestParam String token) {
        if (!"local".equals(localObjectStorage.type())) {
            throw ApiException.notFound("Local storage endpoint");
        }
        DownloadClaims claims = tokens.validateDownloadToken(token);
        StoredObjectMetadata meta = localObjectStorage.head(claims.key());
        if (meta == null) throw ApiException.notFound("File");
        String filename = URLEncoder.encode(claims.filename(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + filename)
                .contentType(meta.contentType() == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(meta.contentType()))
                .contentLength(meta.sizeBytes())
                .body(new InputStreamResource(localObjectStorage.get(claims.key())));
    }
}
