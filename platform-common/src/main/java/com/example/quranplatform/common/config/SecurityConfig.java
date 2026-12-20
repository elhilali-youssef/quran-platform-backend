package com.example.quranplatform.common.config;

import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.AuthCookieFilter;
import com.example.quranplatform.common.security.AuthCookies;
import com.example.quranplatform.common.security.CsrfProtectionFilter;
import com.example.quranplatform.common.util.CorrelationIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final AppProperties properties;
    private final ObjectMapper objectMapper;
    private final AuthCookies authCookies;
    private final AuthCookieFilter authCookieFilter;
    private final CsrfProtectionFilter csrfProtectionFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .addFilterAfter(csrfProtectionFilter, CorsFilter.class)
                .addFilterBefore(authCookieFilter, BearerTokenAuthenticationFilter.class)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/internal/**").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/v1/storage/local/**").permitAll()
                        .requestMatchers("/api/v1/auth/login", "/api/v1/auth/register", "/api/v1/auth/logout", "/api/v1/auth/session").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .bearerTokenResolver(bearerTokenResolver())
                        .jwt(jwt -> jwt.decoder(jwtDecoder()).jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint((req, res, ex) -> writeProblem(res, 401, "Unauthorized", ErrorCodes.UNAUTHORIZED,
                                "Authentication is required or the access token is invalid."))
                        .accessDeniedHandler((req, res, ex) -> writeProblem(res, 403, "Forbidden", ErrorCodes.FORBIDDEN,
                                "You are not allowed to perform this action.")))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeProblem(res, 401, "Unauthorized", ErrorCodes.UNAUTHORIZED,
                                "Authentication is required or the access token is invalid."))
                        .accessDeniedHandler((req, res, e) -> writeProblem(res, 403, "Forbidden", ErrorCodes.FORBIDDEN,
                                "You are not allowed to perform this action.")))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable());
        return http.build();
    }

    @Bean
    public BearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return request -> {
            if (request.getHeader(HttpHeaders.AUTHORIZATION) != null) {
                return delegate.resolve(request);
            }
            Object attribute = request.getAttribute(AuthCookieFilter.ACCESS_TOKEN_ATTRIBUTE);
            if (attribute instanceof String token && !token.isBlank()) return token;
            return authCookies.accessToken(request);
        };
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        String issuer = properties.getSecurity().getIssuerUri();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(issuer.replaceAll("/+$", "") + "/protocol/openid-connect/certs").build();
        OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(issuer);
        OAuth2TokenValidator<Jwt> audience = jwt -> {
            String expected = properties.getSecurity().getAudience();
            if (expected == null || expected.isBlank()) return OAuth2TokenValidatorResult.success();
            List<String> aud = jwt.getAudience();
            if (aud != null && (aud.contains(expected) || aud.contains("account") && expected.equals("account"))) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "The required audience is missing.", null));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, audience));
        return decoder;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::authorities);
        converter.setPrincipalClaimName("sub");
        return converter;
    }

    @SuppressWarnings("unchecked")
    private Collection<GrantedAuthority> authorities(Jwt jwt) {
        List<GrantedAuthority> result = new ArrayList<>();
        Object realm = jwt.getClaims().get("realm_access");
        if (realm instanceof Map<?, ?> realmMap && realmMap.get("roles") instanceof Collection<?> roles) {
            for (Object role : roles) result.add(new SimpleGrantedAuthority("ROLE_" + role.toString().toUpperCase()));
        }
        Object resource = jwt.getClaims().get("resource_access");
        if (resource instanceof Map<?, ?> resourceMap) {
            Object client = resourceMap.get(properties.getSecurity().getAudience());
            if (client instanceof Map<?, ?> clientMap && clientMap.get("roles") instanceof Collection<?> roles) {
                for (Object role : roles) result.add(new SimpleGrantedAuthority("ROLE_" + role.toString().toUpperCase()));
            }
        }
        return result;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(properties.getSecurity().getCorsAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "If-Match", "If-None-Match", "X-Requested-With", "X-Trace-Id", "X-XSRF-TOKEN"));
        config.setExposedHeaders(List.of("ETag", "X-Trace-Id", "Location"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private void writeProblem(jakarta.servlet.http.HttpServletResponse response, int status, String title, String code, String detail)
            throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://api.quran-platform.example/problems/" + code.toLowerCase().replace('_', '-'));
        body.put("title", title);
        body.put("status", status);
        body.put("detail", detail);
        body.put("code", code);
        String traceId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (traceId != null) body.put("traceId", traceId);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
