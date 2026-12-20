package com.example.quranplatform.quran.dto;

import java.util.List;

public record AyahDetailDto(AyahDto ayah, List<RegionDto> regions) {}
