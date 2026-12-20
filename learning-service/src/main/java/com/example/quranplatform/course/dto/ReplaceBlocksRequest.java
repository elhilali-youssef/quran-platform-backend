package com.example.quranplatform.course.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record ReplaceBlocksRequest(@NotNull List<BlockInput> blocks, Long expectedVersion) {}
