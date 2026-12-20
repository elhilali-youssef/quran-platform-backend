package com.example.quranplatform.audio.provider;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Maps Warsh ayah numbers to the Hafs-numbered EveryAyah MP3 file for ayahs whose boundaries
 * align 1:1 between the two readings.
 *
 * <p>Derived from {@code quran-ws/quran-text} {@code data/ayah-map.json} (format
 * {@code quran-ayah-map} v1.0, generated 2026-09-08; data licensed CC BY 4.0 by Quran.ws).
 * Only entries whose relation is {@code same} and where the Warsh ayah comes from exactly one
 * Hafs ayah are included. Split, merged, shifted and unnumbered ayahs are deliberately omitted
 * so a recording is never attached to the wrong Warsh ayah.</p>
 */
public final class WarshAyahMapping {
    private static final String RESOURCE = "/audio/warsh-ayah-map.tsv";
    private static final Map<Integer, Map<Integer, Integer>> BY_SURAH = load();

    private WarshAyahMapping() {
    }

    /** Unmodifiable Warsh ayah -> Hafs ayah map for one surah, ordered by Warsh ayah. */
    public static Map<Integer, Integer> forSurah(int surahNumber) {
        return BY_SURAH.getOrDefault(surahNumber, Map.of());
    }

    /** Hafs-numbered EveryAyah file ayah for a Warsh ayah, or {@code null} when no 1:1 mapping exists. */
    public static Integer hafsAyahForWarsh(int surahNumber, int warshAyah) {
        return forSurah(surahNumber).get(warshAyah);
    }

    private static Map<Integer, Map<Integer, Integer>> load() {
        Map<Integer, Map<Integer, Integer>> mutable = new TreeMap<>();
        try (InputStream in = WarshAyahMapping.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource " + RESOURCE);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                int lineNumber = 0;
                while ((line = reader.readLine()) != null) {
                    lineNumber++;
                    if (line.isBlank() || line.startsWith("#")) continue;
                    String[] parts = line.split("\t");
                    if (parts.length != 3) {
                        throw new IllegalStateException("Malformed Warsh ayah map line " + lineNumber);
                    }
                    int surah = parseInt(parts[0], lineNumber);
                    int warshAyah = parseInt(parts[1], lineNumber);
                    int hafsAyah = parseInt(parts[2], lineNumber);
                    if (surah < 1 || surah > 114 || warshAyah < 1 || hafsAyah < 1) {
                        throw new IllegalStateException("Out-of-range Warsh ayah map line " + lineNumber);
                    }
                    Integer previous = mutable.computeIfAbsent(surah, k -> new LinkedHashMap<>())
                            .put(warshAyah, hafsAyah);
                    if (previous != null) {
                        throw new IllegalStateException("Duplicate Warsh ayah mapping for " + surah + ":" + warshAyah);
                    }
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read " + RESOURCE, ex);
        }
        Map<Integer, Map<Integer, Integer>> frozen = new TreeMap<>();
        mutable.forEach((surah, ayahs) -> frozen.put(surah, Collections.unmodifiableMap(new LinkedHashMap<>(ayahs))));
        return Collections.unmodifiableMap(frozen);
    }

    private static int parseInt(String value, int lineNumber) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Invalid number in Warsh ayah map line " + lineNumber, ex);
        }
    }
}
