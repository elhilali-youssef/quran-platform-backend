package com.example.quranplatform.quran.dto;

public record ImportCommand(String providerKey, String editionCode, String editionName, String riwayahCode,
                            String versionLabel, String sourceName, String sourceVersion, String sourceUrl,
                            String licenseName, String licenseUrl, String attribution, String declaredTotalAyahs) {}
