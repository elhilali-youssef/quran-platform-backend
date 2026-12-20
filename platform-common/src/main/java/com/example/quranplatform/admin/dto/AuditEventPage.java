package com.example.quranplatform.admin.dto;

import java.util.List;

public record AuditEventPage(List<AuditEventDto> content, long totalElements) {}
