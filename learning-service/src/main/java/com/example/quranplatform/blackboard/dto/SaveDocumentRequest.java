package com.example.quranplatform.blackboard.dto;

import jakarta.validation.constraints.NotNull;

public record SaveDocumentRequest(@NotNull Object document, @NotNull Long expectedVersion) {}
