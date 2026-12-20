package com.example.quranplatform.audio.provider;

import com.example.quranplatform.common.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads an EveryAyah.com Warsh per-ayah MP3 directory listing.
 * EveryAyah serves one CBR MP3 per ayah; the file size and configured bitrate give an
 * estimated duration used for playback metadata. Rights: credit the reciter and EveryAyah.com,
 * link back, non-commercial use, do not alter the recordings (see Maqra RIGHTS.md).
 */
@Component
public class EveryAyahWarshCatalog {
    private static final Logger log = LoggerFactory.getLogger(EveryAyahWarshCatalog.class);
    private static final Pattern ROW = Pattern.compile("href=\"[^\"]*/(\\d{6})\\.mp3\"[\\s\\S]{0,800}?<td data-order=\"(\\d+)\">");
    private static final long SAFETY_MARGIN_MS = 500;

    public record Track(String code, int surahNumber, int ayahNumber, long sizeBytes, String url, long estimatedDurationMs) {}

    public Map<String, Track> load(AppProperties.Quran.FreeWarshAudio.ReciterSource cfg) {
        String base = cfg.getSourceBaseUrl();
        if (base == null || base.isBlank()) {
            throw new IllegalStateException("Free Warsh audio source URL is empty for reciter '" + cfg.getCode() + "'.");
        }
        if (cfg.getBitrateKbps() <= 0) {
            throw new IllegalStateException("Free Warsh audio bitrate must be positive for reciter '" + cfg.getCode() + "'.");
        }
        if (!base.endsWith("/")) base = base + "/";
        String html = fetch(base);
        Map<String, Track> tracks = parseListing(html, base, cfg.getBitrateKbps());
        if (tracks.size() < 5000) {
            throw new IllegalStateException("EveryAyah Warsh listing for '" + cfg.getCode()
                    + "' returned only " + tracks.size() + " tracks.");
        }
        log.info("Loaded {} EveryAyah Warsh audio track(s) for '{}' from {} ({} kbps)",
                tracks.size(), cfg.getCode(), base, cfg.getBitrateKbps());
        return tracks;
    }

    static Map<String, Track> parseListing(String html, String baseUrl, int bitrateKbps) {
        if (bitrateKbps <= 0) throw new IllegalArgumentException("bitrateKbps must be positive");
        String base = baseUrl.endsWith("/") ? baseUrl : baseUrl + "/";
        Map<String, Track> tracks = new LinkedHashMap<>();
        Matcher m = ROW.matcher(html);
        while (m.find()) {
            String code = m.group(1);
            long bytes = Long.parseLong(m.group(2));
            int surah = Integer.parseInt(code.substring(0, 3));
            int ayah = Integer.parseInt(code.substring(3, 6));
            long durationMs = estimateDurationMs(bytes, bitrateKbps);
            tracks.put(code, new Track(code, surah, ayah, bytes, base + code + ".mp3", durationMs));
        }
        return tracks;
    }

    /** CBR bytes per millisecond = kbps / 8; adds a small safety margin for onended playback. */
    static long estimateDurationMs(long sizeBytes, int bitrateKbps) {
        if (bitrateKbps <= 0) throw new IllegalArgumentException("bitrateKbps must be positive");
        double bytesPerMs = bitrateKbps / 8.0;
        return Math.max(1, Math.round(sizeBytes / bytesPerMs) + SAFETY_MARGIN_MS);
    }

    private String fetch(String url) {
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(30))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMinutes(2))
                    .header("User-Agent", "quran-platform/1.0")
                    .GET()
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("EveryAyah Warsh listing returned HTTP " + response.statusCode() + ".");
            }
            return response.body();
        } catch (IOException ex) {
            throw new IllegalStateException("EveryAyah Warsh listing download failed: " + ex.getMessage(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("EveryAyah Warsh listing download was interrupted.", ex);
        }
    }
}
