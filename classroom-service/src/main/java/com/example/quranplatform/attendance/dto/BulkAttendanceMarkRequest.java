package com.example.quranplatform.attendance.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BulkAttendanceMarkRequest(@NotEmpty @Size(max = 500) List<@NotNull AttendanceRecordInput> records) {}
