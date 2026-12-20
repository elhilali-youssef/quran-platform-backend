package com.example.quranplatform.common.security;

import com.example.quranplatform.common.security.keycloak.KeycloakAuthClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Base64;

/**
 * Reads the HttpOnly access cookie and refreshes it with the refresh cookie when it is expired.
 * Bearer-token clients are unaffected because requests with an Authorization header are skipped.
 */
@Component
@RequiredArgsConstructor
public class AuthCookieFilter extends OncePerRequestFilter {
    public static final String ACCESS_TOKEN_ATTRIBUTE = AuthCookieFilter.class.getName() + ".accessToken";

    private final AuthCookies cookies;
    private final KeycloakAuthClient keycloakAuth;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/")) return true;
        if (request.getHeader(HttpHeaders.AUTHORIZATION) != null) return true;
        return path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/register")
                || path.equals("/api/v1/auth/logout");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String accessToken = cookies.accessToken(request);
        if (accessToken != null && !isExpiredOrInvalid(accessToken)) {
            request.setAttribute(ACCESS_TOKEN_ATTRIBUTE, accessToken);
            filterChain.doFilter(request, response);
            return;
        }
        String refreshToken = cookies.refreshToken(request);
        if (refreshToken != null) {
            try {
                KeycloakAuthClient.TokenSet refreshed = keycloakAuth.refresh(refreshToken);
                cookies.write(response, refreshed.accessToken(), refreshed.refreshToken(), refreshed.expiresInSeconds());
                request.setAttribute(ACCESS_TOKEN_ATTRIBUTE, refreshed.accessToken());
            } catch (RuntimeException e) {
                cookies.clear(response);
            }
        } else if (accessToken != null) {
            cookies.clear(response);
        }
        filterChain.doFilter(request, response);
    }

    private boolean isExpiredOrInvalid(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length < 2) return true;
            byte[] payload = Base64.getUrlDecoder().decode(parts[1]);
            JsonNode node = objectMapper.readTree(payload);
            long expiresAt = node.path("exp").asLong(0);
            return expiresAt <= (System.currentTimeMillis() / 1000) + 15;
        } catch (Exception e) {
            return true;
        }
    }
}
