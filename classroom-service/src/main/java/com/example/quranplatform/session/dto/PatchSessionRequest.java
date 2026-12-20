package com.example.quranplatform.session.dto;

import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record PatchSessionRequest(@Size(max = 300) String topic, @Size(max = 4000) String objectives,
                                  Instant scheduledStartAt, Instant scheduledEndAt, @Size(max = 64) String timezone,
                                  @Size(max = 500) String meetUrl, @Size(max = 255) String meetSpaceResourceName,
                                  Boolean verseActivityEnabled, Instant verseActivityDeadline,
                                  List<QuranRefRequest> quranReferences, @Size(max = 1000) String reason) {}
