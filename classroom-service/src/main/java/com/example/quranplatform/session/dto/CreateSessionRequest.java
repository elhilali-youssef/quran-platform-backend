package com.example.quranplatform.session.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateSessionRequest(@Size(max = 300) String topic, @Size(max = 4000) String objectives,
                                   @NotNull Instant scheduledStartAt, @NotNull Instant scheduledEndAt,
                                   @Size(max = 64) String timezone, @Size(max = 500) String meetUrl,
                                   @Size(max = 255) String meetSpaceResourceName, Boolean verseActivityEnabled,
                                   Instant verseActivityDeadline) {}
