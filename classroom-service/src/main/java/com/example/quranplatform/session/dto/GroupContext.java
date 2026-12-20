package com.example.quranplatform.session.dto;

import java.util.UUID;

public record GroupContext(UUID id, String name, String timezone, String status) {}
