package com.example.quranplatform.session.dto;

import java.util.List;
import java.util.Map;

public record CorrectionsPanel(Map<String, Integer> counts, int visibleCount, List<CorrectionItem> items) {}
