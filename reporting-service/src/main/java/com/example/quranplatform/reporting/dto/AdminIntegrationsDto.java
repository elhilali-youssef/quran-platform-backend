package com.example.quranplatform.reporting.dto;

public record AdminIntegrationsDto(boolean emailEnabled, boolean whatsappEnabled,
                                   boolean keycloakAdminEnabled, String storageType) {}
