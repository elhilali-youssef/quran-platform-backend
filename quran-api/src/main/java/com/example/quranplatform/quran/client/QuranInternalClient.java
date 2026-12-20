package com.example.quranplatform.quran.client;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.quran.dto.SurahDto;
import com.example.quranplatform.quran.service.QuranReferenceLookup;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** HTTP client for quran-service internal APIs (canonical Quran text lookup and reporting summaries). */
@Component
public class QuranInternalClient implements QuranReferenceLookup {
    private final InternalClient http;
    private final AppProperties properties;

    public QuranInternalClient(InternalClient http, AppProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    private String base() { return properties.getClients().getQuranUrl(); }

    public AyahInfo requireAyahById(UUID ayahId) {
        return http.get(base(), "/internal/v1/quran/ayah-by-id/" + ayahId, AyahInfo.class);
    }

    public AyahInfo requireAyah(UUID editionId, int surahNumber, int ayahNumber) {
        return http.get(base(), "/internal/v1/quran/ayah?editionId=" + editionId + "&surahNumber=" + surahNumber
                + "&ayahNumber=" + ayahNumber, AyahInfo.class);
    }

    @Override
    public ResolvedAyah resolve(UUID editionId, int surahNumber, int ayahNumber) {
        return http.get(base(), "/internal/v1/quran/resolve?editionId=" + editionId + "&surahNumber=" + surahNumber
                + "&ayahNumber=" + ayahNumber, ResolvedAyah.class);
    }

    public SurahDto[] listSurahs(UUID editionId) {
        SurahDto[] arr = http.get(base(), "/internal/v1/quran/editions/" + editionId + "/surahs", SurahDto[].class);
        return arr == null ? new SurahDto[0] : arr;
    }

    public QuranDtos.EditionStats editionStats() {
        return http.get(base(), "/internal/v1/quran/editions/stats", QuranDtos.EditionStats.class);
    }

    public QuranDtos.ReadingPositionSummary latestReadingPosition(UUID userId) {
        try {
            return http.get(base(), "/internal/v1/quran/reading-positions/latest?userId=" + userId,
                    QuranDtos.ReadingPositionSummary.class);
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return null;
            throw e;
        }
    }
}
