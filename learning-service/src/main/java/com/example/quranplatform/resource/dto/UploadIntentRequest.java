package com.example.quranplatform.resource.dto;

import com.example.quranplatform.resource.entity.ResourcePurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UploadIntentRequest(@NotNull UUID groupId, ResourcePurpose purpose, @NotBlank @Size(max = 250) String title,
                                  @Size(max = 2000) String description, @NotBlank @Size(max = 300) String filename,
                                  @NotBlank @Size(max = 150) String contentType, long sizeBytes,
                                  @Size(max = 64) String checksumSha256) {}
