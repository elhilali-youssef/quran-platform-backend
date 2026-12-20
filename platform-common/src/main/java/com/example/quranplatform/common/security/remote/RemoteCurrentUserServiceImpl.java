package com.example.quranplatform.common.security.remote;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Resolves and auto-provisions users through access-service's internal directory endpoint.
 * Used by every service except access-service itself, which provides a local CurrentUserService bean.
 */
@RequiredArgsConstructor
public class RemoteCurrentUserServiceImpl implements CurrentUserService {
    private static final long CACHE_TTL_MS = 30_000;
    private final InternalClient internalClient;
    private final AppProperties properties;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    @Override
    public CurrentUser requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED, "Authentication is required.");
        }
        String subject = jwt.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED, "Token subject is missing.");
        }
        Set<String> authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toCollection(LinkedHashSet::new));
        String email = claim(jwt, "email");
        String name = claim(jwt, "name");
        if (name == null) name = claim(jwt, "preferred_username");
        String cacheKey = subject + "|" + String.join(",", authorities);
        CacheEntry entry = cache.get(cacheKey);
        if (entry != null && entry.expiresAt > System.currentTimeMillis()) {
            return entry.user;
        }
        ResolvedUser resolved = internalClient.post(properties.getClients().getAccessUrl(), "/internal/v1/users/resolve",
                new ResolveRequest(subject, email, name, authorities), ResolvedUser.class);
        if (resolved == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED, "Unable to resolve authenticated user.");
        }
        CurrentUser user = new CurrentUser(resolved.id(), resolved.subject(), resolved.email(), resolved.fullName(),
                resolved.authorities() == null ? authorities : resolved.authorities(), resolved.platformAdmin());
        cache.put(cacheKey, new CacheEntry(user, System.currentTimeMillis() + CACHE_TTL_MS));
        return user;
    }

    @Override
    public CurrentUser requirePlatformAdmin() {
        CurrentUser user = requireCurrentUser();
        if (!user.platformAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        }
        return user;
    }

    private String claim(Jwt jwt, String name) {
        Object v = jwt.getClaims().get(name);
        return v == null ? null : v.toString();
    }

    private record CacheEntry(CurrentUser user, long expiresAt) {}
    public record ResolveRequest(String subject, String email, String fullName, Set<String> authorities) {}
    public record ResolvedUser(UUID id, String subject, String email, String fullName, Set<String> authorities, boolean platformAdmin) {}
}
