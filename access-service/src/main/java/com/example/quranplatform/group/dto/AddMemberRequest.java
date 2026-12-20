package com.example.quranplatform.group.dto;

import com.example.quranplatform.group.entity.MembershipRole;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record AddMemberRequest(@NotNull UUID userId, @NotNull MembershipRole role,
                                LocalDate validFrom, LocalDate validUntil) {}
