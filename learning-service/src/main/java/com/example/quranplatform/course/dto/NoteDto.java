package com.example.quranplatform.course.dto;

import java.time.Instant;
import java.util.UUID;

public record NoteDto(UUID id, UUID lessonId, String noteText, String visibility, Instant createdAt, Instant updatedAt) {}
