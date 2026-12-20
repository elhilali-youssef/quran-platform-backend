package com.example.quranplatform.audio.provider;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WarshAyahMappingTest {
    @Test
    void mapsOnlyOneToOneAlignedWarshAyahsToHafsFiles() {
        assertThat(WarshAyahMapping.forSurah(1)).containsExactly(
                Map.entry(1, 2), Map.entry(2, 3), Map.entry(3, 4), Map.entry(4, 5), Map.entry(5, 6));
        assertThat(WarshAyahMapping.hafsAyahForWarsh(1, 5)).isEqualTo(6);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(1, 6)).isNull();
        assertThat(WarshAyahMapping.hafsAyahForWarsh(1, 7)).isNull();

        assertThat(WarshAyahMapping.forSurah(2)).doesNotContainKey(1);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(2, 2)).isEqualTo(3);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(10, 1)).isEqualTo(1);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(10, 109)).isEqualTo(109);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(40, 25)).isEqualTo(25);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(40, 26)).isNull();
        assertThat(WarshAyahMapping.hafsAyahForWarsh(57, 22)).isEqualTo(23);
        assertThat(WarshAyahMapping.hafsAyahForWarsh(57, 23)).isNull();
        assertThat(WarshAyahMapping.forSurah(103)).isEmpty();
        assertThat(WarshAyahMapping.forSurah(114)).hasSize(6);
    }

    @Test
    void bundledMapCovers6019AlignedAyahsAcrossTheQuran() {
        int mapped = 0;
        int surahsWithMapping = 0;
        for (int surah = 1; surah <= 114; surah++) {
            Map<Integer, Integer> ayahs = WarshAyahMapping.forSurah(surah);
            if (!ayahs.isEmpty()) surahsWithMapping++;
            mapped += ayahs.size();
        }
        assertThat(surahsWithMapping).isEqualTo(113);
        assertThat(mapped).isEqualTo(6019);
    }
}
