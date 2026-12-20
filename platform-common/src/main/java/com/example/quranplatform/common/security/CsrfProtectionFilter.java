package com.example.quranplatform.common.security;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.util.CorrelationIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Double-submit cookie CSRF protection for browser sessions.
 * A readable XSRF-TOKEN cookie is issued; state-changing requests must echo it in X-XSRF-TOKEN.
 * Bearer-token API clients without session cookies are not affected.
 */
@Component
@RequiredArgsConstructor
public class CsrfProtectionFilter extends OncePerRequestFilter {
    public static final String CSRF_COOKIE = "XSRF-TOKEN";
    public static final String CSRF_HEADER = "X-XSRF-TOKEN";

    private final AuthCookies authCookies;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String cookieToken = readCookie(request);
        if (cookieToken == null) {
            cookieToken = UUID.randomUUID().toString();
            ResponseCookie cookie = ResponseCookie.from(CSRF_COOKIE, cookieToken)
                    .httpOnly(false)
                    .secure(properties.getSecurity().isCookieSecure())
                    .sameSite("Lax")
                    .path("/")
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
        if (requiresProtection(request)) {
            String headerToken = request.getHeader(CSRF_HEADER);
            if (headerToken == null || !MessageDigest.isEqual(
                    cookieToken.getBytes(StandardCharsets.UTF_8), headerToken.getBytes(StandardCharsets.UTF_8))) {
                writeForbidden(response);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean requiresProtection(HttpServletRequest request) {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method) || "TRACE".equals(method)) {
            return false;
        }
        String path = request.getRequestURI();
        if (path.startsWith("/api/v1/auth/")) return true;
        return authCookies.hasSessionCookie(request);
    }

    private String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (CSRF_COOKIE.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void writeForbidden(HttpServletResponse response) throws IOException {
        response.setStatus(403);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://api.quran-platform.example/problems/forbidden");
        body.put("title", "Forbidden");
        body.put("status", 403);
        body.put("detail", "Invalid or missing CSRF token.");
        body.put("code", ErrorCodes.FORBIDDEN);
        String traceId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (traceId != null) body.put("traceId", traceId);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
