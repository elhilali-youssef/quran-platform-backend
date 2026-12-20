package com.example.quranplatform.quran.dto;

public record RegionDto(int pageNumber, int regionIndex, double x, double y, double width, double height,
                        boolean normalized, Integer lineIndex) {}
