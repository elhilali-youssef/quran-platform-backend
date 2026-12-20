package com.example.quranplatform.attendance.dto;

import com.example.quranplatform.attendance.entity.AttendanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PatchAttendanceRequest(@NotNull AttendanceStatus status, @Size(max = 1000) String note) {}
