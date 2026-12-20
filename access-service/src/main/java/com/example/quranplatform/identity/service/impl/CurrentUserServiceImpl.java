package com.example.quranplatform.identity.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.entity.UserStatus;
import com.example.quranplatform.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Access-service's local resolver: validates the JWT subject against the user directory,
 * auto-provisions the internal user on first request and applies account status rules.
 */
@Service
@RequiredArgsConstructor
public class CurrentUserServiceImpl implements CurrentUserService {
    private final UserRepository userRepository;
    private final AppProperties properties;
    private final AuditService auditService;

    @Transactional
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
                .map(GrantedAuthority::getAuthority).collect(Collectors.toUnmodifiableSet());
        return resolve(subject, claim(jwt, "email"), claim(jwt, "name"), authorities, Map.of("ip", "jwt"));
    }

    @Transactional
    public CurrentUser resolve(String subject, String email, String name, Set<String> authorities, Map<String, Object> extra) {
        AppUser user = userRepository.findByKeycloakSubject(subject)
                .orElseGet(() -> provision(subject, email, name));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "This account is not active.");
        }
        boolean admin = authorities.contains("ROLE_PLATFORM_ADMIN");
        return new CurrentUser(user.getId(), subject, user.getEmail(), user.getFullName(), authorities, admin);
    }

    private AppUser provision(String subject, String email, String name) {
        if (!properties.getSecurity().isAutoProvision()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
                    "No internal user is linked to this identity. Ask an administrator to provision the account.");
        }
        AppUser user = new AppUser();
        user.setKeycloakSubject(subject);
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT,
                    "An internal account with this email already exists and is linked to a different identity.");
        }
        user.setEmail(email);
        String displayName = name == null || name.isBlank() ? "User" : name;
        user.setFullName(displayName);
        user.setStatus(UserStatus.ACTIVE);
        AppUser saved = userRepository.save(user);
        auditService.record(saved.getId(), subject, "USER_PROVISIONED", "USER", saved.getId().toString(), null,
                Map.of("email", saved.getEmail() == null ? "" : saved.getEmail(), "fullName", saved.getFullName()), "First valid login");
        return saved;
    }

    private String claim(Jwt jwt, String name) {
        Object v = jwt.getClaims().get(name);
        return v == null ? null : v.toString();
    }

    @Transactional
    public CurrentUser requirePlatformAdmin() {
        CurrentUser user = requireCurrentUser();
        if (!user.platformAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        }
        return user;
    }
}
