package com.example.quranplatform.quran.provider;

import com.example.quranplatform.common.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Fetches the free KFGQPC Uthmanic Warsh dataset archive (mirrored by quran.ws from
 * download.qurancomplex.gov.sa), verifies its SHA-256 and extracts the JSON file consumed by
 * {@link KfgqpcWarshJsonProvider}.
 */
@Component
@RequiredArgsConstructor
public class FreeWarshArchiveSource {
    private static final Logger log = LoggerFactory.getLogger(FreeWarshArchiveSource.class);
    private final AppProperties properties;

    public byte[] loadDatasetJson() {
        AppProperties.Quran.FreeWarsh cfg = properties.getQuran().getFreeWarsh();
        byte[] archive = loadArchive(cfg);
        String actual = sha256(archive);
        if (!actual.equalsIgnoreCase(cfg.getSourceSha256())) {
            throw new IllegalStateException("Warsh dataset checksum mismatch. Expected " + cfg.getSourceSha256() + ", got " + actual + ".");
        }
        return extractMember(archive, cfg.getArchiveMember());
    }

    private byte[] loadArchive(AppProperties.Quran.FreeWarsh cfg) {
        Path cacheFile = cacheFile(cfg);
        if (cacheFile != null && Files.isRegularFile(cacheFile)) {
            try {
                byte[] cached = Files.readAllBytes(cacheFile);
                if (sha256(cached).equalsIgnoreCase(cfg.getSourceSha256())) {
                    log.info("Using cached Warsh dataset archive {}", cacheFile);
                    return cached;
                }
                log.warn("Cached Warsh dataset archive {} has an unexpected checksum; downloading a fresh copy.", cacheFile);
            } catch (IOException ex) {
                log.warn("Could not read cached Warsh dataset archive {}: {}", cacheFile, ex.getMessage());
            }
        }
        byte[] downloaded = download(cfg);
        storeCache(cacheFile, downloaded);
        return downloaded;
    }

    private byte[] download(AppProperties.Quran.FreeWarsh cfg) {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(30))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(cfg.getSourceUrl()))
                    .timeout(Duration.ofMinutes(3))
                    .header("User-Agent", "quran-platform/1.0")
                    .GET()
                    .build();
            log.info("Downloading free KFGQPC Warsh dataset from {}", cfg.getSourceUrl());
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Warsh dataset download returned HTTP " + response.statusCode() + ".");
            }
            return response.body();
        } catch (IOException ex) {
            throw new IllegalStateException("Warsh dataset download failed: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Warsh dataset download was interrupted.", ex);
        }
    }

    private void storeCache(Path cacheFile, byte[] bytes) {
        if (cacheFile == null) return;
        try {
            Files.createDirectories(cacheFile.toAbsolutePath().getParent());
            Path tmp = cacheFile.resolveSibling(cacheFile.getFileName() + ".tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, cacheFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            log.warn("Could not cache Warsh dataset archive at {}: {}", cacheFile, ex.getMessage());
        }
    }

    private Path cacheFile(AppProperties.Quran.FreeWarsh cfg) {
        if (cfg.getCacheDir() == null || cfg.getCacheDir().isBlank()) return null;
        String fileName = "warsh-dataset.zip";
        try {
            String path = URI.create(cfg.getSourceUrl()).getPath();
            if (path != null && !path.isBlank()) {
                String last = path.substring(path.lastIndexOf('/') + 1);
                if (!last.isBlank()) fileName = last;
            }
        } catch (Exception ignored) {
            // keep default file name
        }
        return Path.of(cfg.getCacheDir()).resolve(fileName);
    }

    private byte[] extractMember(byte[] archive, String member) {
        String fileName = member.contains("/") ? member.substring(member.lastIndexOf('/') + 1) : member;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) continue;
                if (name.equals(member) || name.endsWith("/" + member) || name.endsWith("/" + fileName) || name.equals(fileName)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    zip.transferTo(out);
                    return out.toByteArray();
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Warsh dataset archive could not be read: " + ex.getMessage(), ex);
        }
        throw new IllegalStateException("Warsh dataset archive does not contain " + member + ".");
    }

    private String sha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
