package com.example.quranplatform.identity.service.impl;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.identity.dto.AuthSessionDto;
import com.example.quranplatform.identity.dto.RegisterRequest;
import com.example.quranplatform.common.security.keycloak.KeycloakAdminClient;
import com.example.quranplatform.common.security.keycloak.KeycloakAuthClient;
import com.example.quranplatform.identity.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final KeycloakAuthClient keycloakAuth;
    private final KeycloakAdminClient keycloakAdmin;
    private final CurrentUserService currentUserService;

    @Override
    public Tokens login(String email, String password) {
        KeycloakAuthClient.TokenSet tokens = keycloakAuth.login(email.trim().toLowerCase(), password);
        return toTokens(tokens);
    }

    @Override
    public Tokens register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        keycloakAdmin.createSelfRegisteredUser(email, request.fullName().trim(), request.password());
        KeycloakAuthClient.TokenSet tokens = keycloakAuth.login(email, request.password());
        return toTokens(tokens);
    }

    @Override
    public Tokens refresh(String refreshToken) {
        return toTokens(keycloakAuth.refresh(refreshToken));
    }

    @Override
    public void logout(String refreshToken) {
        keycloakAuth.logout(refreshToken);
    }

    @Override
    public AuthSessionDto session() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof Jwt)) {
            return AuthSessionDto.unauthenticated();
        }
        CurrentUser user = currentUserService.requireCurrentUser();
        Set<String> roles = user.authorities().stream()
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .collect(Collectors.toUnmodifiableSet());
        return new AuthSessionDto(true, user.keycloakSubject(), user.email(), user.fullName(), roles);
    }

    private Tokens toTokens(KeycloakAuthClient.TokenSet tokens) {
        return new Tokens(tokens.accessToken(), tokens.refreshToken(), tokens.expiresInSeconds());
    }
}
