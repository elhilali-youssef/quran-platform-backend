package com.example.quranplatform.session.dto;

import com.example.quranplatform.verse.dto.VerseDefinition;
import com.example.quranplatform.verse.dto.VerseSection;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VerseActivityItem(UUID id, UUID studentId, UUID editionId, UUID ayahId, int surahNumber, int ayahNumber,
                                String ayahText, String activityType, List<VerseDefinition> definitions,
                                List<VerseSection> sections, String speechText, String reflectionText,
                                String teacherFeedback, String status,
                                boolean hasSpeech, boolean hasReflection, Integer presentedOrder, Instant submittedAt) {}
