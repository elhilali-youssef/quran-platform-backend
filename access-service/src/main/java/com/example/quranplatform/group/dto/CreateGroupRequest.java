package com.example.quranplatform.group.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateGroupRequest(@NotBlank @Size(max = 200) String name,
                                 @Size(max = 60) String code,
                                 @Size(max = 2000) String description,
                                 @Size(max = 64) String timezone) {}
