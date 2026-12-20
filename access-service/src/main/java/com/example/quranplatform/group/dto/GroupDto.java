package com.example.quranplatform.group.dto;

import java.util.Set;
import java.util.UUID;

public record GroupDto(UUID id, String name, String code, String description, String timezone, String status,
                       Set<String> myRoles, String createdAt) {}
