package com.example.quranplatform.assignment.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SubmitRequest(@Size(max = 10000) String textContent, UUID resourceId, UUID audioResourceId,
                            Integer durationSeconds, Boolean consentConfirmed, Boolean acknowledged,
                            @Size(max = 2000) String acknowledgementNote) {}
