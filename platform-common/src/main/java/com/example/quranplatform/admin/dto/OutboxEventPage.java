package com.example.quranplatform.admin.dto;

import java.util.List;

public record OutboxEventPage(List<OutboxEventDto> content, long totalElements) {}
