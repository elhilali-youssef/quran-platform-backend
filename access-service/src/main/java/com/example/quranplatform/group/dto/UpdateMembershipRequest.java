package com.example.quranplatform.group.dto;

import com.example.quranplatform.group.entity.MembershipStatus;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdateMembershipRequest(MembershipStatus status, LocalDate validUntil, @Size(max = 500) String reason) {}
