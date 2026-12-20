package com.example.quranplatform.quran.service;

import java.util.UUID;

public interface QuranReferenceLookup {
    record ResolvedAyah(UUID ayahId, UUID editionId, int surahNumber, int ayahNumber) {}
    ResolvedAyah resolve(UUID editionId, int surahNumber, int ayahNumber);
}
