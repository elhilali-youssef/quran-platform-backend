package com.example.quranplatform.attendance.dto;

import com.example.quranplatform.attendance.entity.AttendanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AttendanceRecordInput(@NotNull UUID studentId, @NotNull AttendanceStatus status, @Size(max = 1000) String note) {}
