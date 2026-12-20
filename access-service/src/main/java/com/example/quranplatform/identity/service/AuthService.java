package com.example.quranplatform.identity.service;

import com.example.quranplatform.identity.dto.AuthSessionDto;
import com.example.quranplatform.identity.dto.RegisterRequest;

public interface AuthService {
    Tokens login(String email, String password);
    Tokens register(RegisterRequest request);
    Tokens refresh(String refreshToken);
    void logout(String refreshToken);
    AuthSessionDto session();

    record Tokens(String accessToken, String refreshToken, long expiresInSeconds) {}
}
