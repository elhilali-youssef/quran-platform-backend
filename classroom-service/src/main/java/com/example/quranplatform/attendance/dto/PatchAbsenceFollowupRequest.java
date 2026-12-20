package com.example.quranplatform.attendance.dto;

import com.example.quranplatform.attendance.entity.AbsenceFollowupStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PatchAbsenceFollowupRequest(@NotNull AbsenceFollowupStatus status, @Size(max = 2000) String resolutionNote) {}
