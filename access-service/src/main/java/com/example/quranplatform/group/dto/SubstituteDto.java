package com.example.quranplatform.group.dto;

import java.time.LocalDate;
import java.util.UUID;

public record SubstituteDto(UUID id, UUID groupId, UUID userId, String fullName, String email, LocalDate validFrom,
                            LocalDate validUntil, UUID createdBy) {}
