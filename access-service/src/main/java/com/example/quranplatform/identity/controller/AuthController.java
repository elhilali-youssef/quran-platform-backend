package com.example.quranplatform.identity.controller;

import com.example.quranplatform.common.security.AuthCookies;
import com.example.quranplatform.identity.dto.AuthSessionDto;
import com.example.quranplatform.identity.dto.LoginRequest;
import com.example.quranplatform.identity.dto.RegisterRequest;
import com.example.quranplatform.identity.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication")
public class AuthController {
    private final AuthService authService;
    private final AuthCookies cookies;

    @PostMapping("/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthService.Tokens tokens = authService.login(request.email(), request.password());
        cookies.write(response, tokens.accessToken(), tokens.refreshToken(), tokens.expiresInSeconds());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(@Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        AuthService.Tokens tokens = authService.register(request);
        cookies.write(response, tokens.accessToken(), tokens.refreshToken(), tokens.expiresInSeconds());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        authService.logout(cookies.refreshToken(request));
        cookies.clear(response);
    }

    @GetMapping("/session")
    public AuthSessionDto session() {
        return authService.session();
    }
}
