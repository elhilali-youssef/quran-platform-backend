package com.example.quranplatform.common.security.remote;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RemoteCurrentUserServiceImplTest {
    private InternalClient internalClient;
    private AppProperties properties;
    private RemoteCurrentUserServiceImpl service;

    @BeforeEach
    void setUp() {
        internalClient = mock(InternalClient.class);
        properties = new AppProperties();
        service = new RemoteCurrentUserServiceImpl(internalClient, properties);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(String subject, String... roles) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(subject)
                .claim("email", subject + "@test.local")
                .claim("name", "User " + subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        List<SimpleGrantedAuthority> authorities = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, authorities, subject));
    }

    @Test
    void requiresAuthenticatedJwtPrincipal() {
        assertThatThrownBy(() -> service.requireCurrentUser())
                .isInstanceOf(ApiException.class)
                .extracting("status", "code")
                .containsExactly(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED);
    }

    @Test
    void resolvesViaAccessServiceAndCachesBySubjectAndAuthorities() {
        authenticate("sub-cached", "STUDENT");
        UUID id = UUID.randomUUID();
        var resolved = new RemoteCurrentUserServiceImpl.ResolvedUser(id, "sub-cached", "sub-cached@test.local",
                "Resolved Name", Set.of("ROLE_STUDENT"), false);
        when(internalClient.post(eq(properties.getClients().getAccessUrl()), eq("/internal/v1/users/resolve"),
                any(), eq(RemoteCurrentUserServiceImpl.ResolvedUser.class))).thenReturn(resolved);

        CurrentUser first = service.requireCurrentUser();
        CurrentUser second = service.requireCurrentUser();

        assertThat(first.id()).isEqualTo(id);
        assertThat(first.email()).isEqualTo("sub-cached@test.local");
        assertThat(first.fullName()).isEqualTo("Resolved Name");
        assertThat(second).isEqualTo(first);
        verify(internalClient, times(1)).post(eq(properties.getClients().getAccessUrl()),
                eq("/internal/v1/users/resolve"), any(), eq(RemoteCurrentUserServiceImpl.ResolvedUser.class));

        assertThatThrownBy(() -> service.requirePlatformAdmin())
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void platformAdminFlagFromResolutionControlsAdminRequirement() {
        authenticate("sub-admin", "PLATFORM_ADMIN");
        var resolved = new RemoteCurrentUserServiceImpl.ResolvedUser(UUID.randomUUID(), "sub-admin",
                "admin@test.local", "Admin", Set.of("ROLE_PLATFORM_ADMIN"), true);
        when(internalClient.post(eq(properties.getClients().getAccessUrl()), eq("/internal/v1/users/resolve"),
                any(), eq(RemoteCurrentUserServiceImpl.ResolvedUser.class))).thenReturn(resolved);

        CurrentUser admin = service.requirePlatformAdmin();
        assertThat(admin.platformAdmin()).isTrue();
        assertThat(admin.hasAuthority("ROLE_PLATFORM_ADMIN")).isTrue();
    }
}
