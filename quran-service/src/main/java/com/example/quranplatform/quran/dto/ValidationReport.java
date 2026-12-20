package com.example.quranplatform.quran.dto;

import java.util.List;
import java.util.Map;

public record ValidationReport(boolean passed, List<String> criticalErrors, List<String> warnings, Map<String, Object> stats) {}
