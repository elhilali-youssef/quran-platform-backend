package com.example.quranplatform.audio.provider;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EveryAyahWarshCatalogTest {
    private static final String LISTING = """
            <tr><td><a href="https://everyayah.com/data/warsh/test/010001.mp3">010001.mp3</a></td><td data-order="16000">16 KB</td></tr>
            <tr><td><a href="https://everyayah.com/data/warsh/test/010002.mp3">010002.mp3</a></td><td data-order="32000">32 KB</td></tr>
            """;

    @Test
    void parsesListingAndEstimatesDurationFromConfiguredBirate() {
        Map<String, EveryAyahWarshCatalog.Track> tracks128 =
                EveryAyahWarshCatalog.parseListing(LISTING, "https://everyayah.com/data/warsh/test", 128);

        assertThat(tracks128).containsOnlyKeys("010001", "010002");
        EveryAyahWarshCatalog.Track first = tracks128.get("010001");
        assertThat(first.surahNumber()).isEqualTo(10);
        assertThat(first.ayahNumber()).isEqualTo(1);
        assertThat(first.url()).isEqualTo("https://everyayah.com/data/warsh/test/010001.mp3");
        assertThat(first.estimatedDurationMs()).isEqualTo(1500);

        Map<String, EveryAyahWarshCatalog.Track> tracks64 =
                EveryAyahWarshCatalog.parseListing(LISTING, "https://everyayah.com/data/warsh/test/", 64);
        assertThat(tracks64.get("010001").estimatedDurationMs()).isEqualTo(2500);
    }
}
