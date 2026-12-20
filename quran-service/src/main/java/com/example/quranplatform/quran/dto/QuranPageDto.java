package com.example.quranplatform.quran.dto;

import java.util.List;
import java.util.UUID;

public record QuranPageDto(UUID editionId, int pageNumber, Integer width, Integer height, String coordinateSpace,
                      String imageUrl, String checksumSha256, List<PageAyahDto> ayahs) {}
