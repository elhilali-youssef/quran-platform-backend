package com.example.quranplatform.identity.dto;

import java.util.Set;

public record AuthSessionDto(boolean authenticated, String subject, String email, String fullName, Set<String> roles) {
    public static AuthSessionDto unauthenticated() {
        return new AuthSessionDto(false, null, null, null, Set.of());
    }
}
