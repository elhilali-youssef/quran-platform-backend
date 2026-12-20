package com.example.quranplatform.common.security.keycloak;

public interface KeycloakAuthClient {
    TokenSet login(String username, String password);
    TokenSet refresh(String refreshToken);
    void logout(String refreshToken);

    record TokenSet(String accessToken, String refreshToken, long expiresInSeconds) {}
}
