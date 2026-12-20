package com.example.quranplatform.blackboard.dto;

import jakarta.validation.constraints.Size;

public record CreatePageRequest(@Size(max = 250) String title) {}
