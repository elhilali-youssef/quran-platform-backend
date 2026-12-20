package com.example.quranplatform.attendance.dto;

import java.util.UUID;

public record AbsenceScanResultDto(UUID groupId, int studentsScanned, int followupsCreated) {}
