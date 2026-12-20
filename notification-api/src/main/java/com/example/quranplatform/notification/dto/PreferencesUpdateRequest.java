package com.example.quranplatform.notification.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PreferencesUpdateRequest(@NotEmpty @Size(max = 200) List<@Valid @NotNull PreferenceInput> preferences) {}
