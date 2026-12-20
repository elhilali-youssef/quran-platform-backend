package com.example.quranplatform.resource.dto;

import jakarta.validation.constraints.Size;

public record CompleteUploadRequest(@Size(max = 64) String checksumSha256) {}
