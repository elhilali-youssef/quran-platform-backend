package com.example.quranplatform.group.dto;

import com.example.quranplatform.group.entity.GroupStatus;

import java.util.UUID;

public record GroupInfo(UUID id, String name, String timezone, GroupStatus status) {}
