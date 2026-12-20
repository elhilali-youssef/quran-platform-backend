package com.example.quranplatform.common.security;

import java.util.Set;
import java.util.UUID;

public record CurrentUser(UUID id, String keycloakSubject, String email, String fullName, Set<String> authorities, boolean platformAdmin) {
    public boolean hasAuthority(String authority) { return authorities.contains(authority); }
}
