package com.example.quranplatform.group.dto;

import java.time.LocalDate;
import java.util.UUID;

public record MemberDto(UUID id, UUID groupId, UUID userId, String fullName, String email, String role, String status,
                        LocalDate validFrom, LocalDate validUntil, UUID createdBy, String createdAt) {}
