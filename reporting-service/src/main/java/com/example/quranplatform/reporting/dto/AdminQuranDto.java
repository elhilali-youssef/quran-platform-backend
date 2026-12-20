package com.example.quranplatform.reporting.dto;

import java.util.List;

public record AdminQuranDto(long editionsTotal, long editionsPublished,
                            List<AdminDatasetSummaryDto> recentDatasets) {}
