package com.example.quranplatform.course.dto;

import com.example.quranplatform.course.entity.ExportFormat;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateExportRequest(ExportFormat format, UUID versionId, @Size(max = 128) String idempotencyKey) {}
