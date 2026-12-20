package com.example.quranplatform.common.security;

import com.example.quranplatform.common.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class AuthCookies {
    public static final String ACCESS_COOKIE = "qp_access";
    public static final String REFRESH_COOKIE = "qp_refresh";
    private static final Duration REFRESH_MAX_AGE = Duration.ofDays(30);

    private final AppProperties properties;

    public String accessToken(HttpServletRequest request) {
        return cookie(request, ACCESS_COOKIE);
    }

    public String refreshToken(HttpServletRequest request) {
        return cookie(request, REFRESH_COOKIE);
    }

    public boolean hasSessionCookie(HttpServletRequest request) {
        return accessToken(request) != null || refreshToken(request) != null;
    }

    public void write(HttpServletResponse response, String accessToken, String refreshToken, long accessExpiresInSeconds) {
        ResponseCookie access = baseCookie(ACCESS_COOKIE, accessToken)
                .maxAge(Duration.ofSeconds(Math.max(60, accessExpiresInSeconds)))
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, access.toString());
        if (refreshToken != null && !refreshToken.isBlank()) {
            ResponseCookie refresh = baseCookie(REFRESH_COOKIE, refreshToken)
                    .maxAge(REFRESH_MAX_AGE)
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, refresh.toString());
        }
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, baseCookie(ACCESS_COOKIE, "").maxAge(Duration.ZERO).build().toString());
        response.addHeader(HttpHeaders.SET_COOKIE, baseCookie(REFRESH_COOKIE, "").maxAge(Duration.ZERO).build().toString());
    }

    private ResponseCookie.ResponseCookieBuilder baseCookie(String name, String value) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(properties.getSecurity().isCookieSecure())
                .sameSite("Lax")
                .path("/api");
    }

    private String cookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                String value = cookie.getValue();
                return value == null || value.isBlank() ? null : value;
            }
        }
        return null;
    }
}
