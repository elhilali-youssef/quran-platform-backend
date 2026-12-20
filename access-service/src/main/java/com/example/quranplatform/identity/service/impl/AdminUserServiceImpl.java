package com.example.quranplatform.identity.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.identity.dto.InviteUserRequest;
import com.example.quranplatform.identity.dto.SetPlatformAdminRequest;
import com.example.quranplatform.identity.dto.UpdateStatusRequest;
import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.entity.UserStatus;
import com.example.quranplatform.common.security.keycloak.KeycloakAdminClient;
import com.example.quranplatform.identity.mapper.UserMapper;
import com.example.quranplatform.identity.repository.UserRepository;
import com.example.quranplatform.identity.service.AdminUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {
    private final UserRepository userRepository;
    private final KeycloakAdminClient keycloak;
    private final AuditService auditService;
    private final UserMapper userMapper;

    public Page<UserDto> list(String q, UserStatus status, Pageable pageable) {
        return userRepository.search(q == null || q.isBlank() ? null : q.trim(), status, pageable).map(userMapper::toDto);
    }

    @Transactional
    public UserDto invite(CurrentUser actor, InviteUserRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT, "A user with this email already exists.");
        }
        String subject = keycloak.createUser(email, req.fullName().trim(), req.platformAdmin());
        AppUser user = new AppUser();
        user.setKeycloakSubject(subject);
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone());
        user.setPreferredLanguage(req.preferredLanguage() == null || req.preferredLanguage().isBlank() ? "ar" : req.preferredLanguage());
        if (req.timezone() != null && !req.timezone().isBlank()) {
            try { java.time.ZoneId.of(req.timezone()); } catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Invalid timezone."); }
            user.setTimezone(req.timezone());
        }
        user.setStatus(UserStatus.ACTIVE);
        AppUser saved = userRepository.save(user);
        try {
            keycloak.sendInvitationActionsEmail(subject);
        } catch (ApiException ignored) {
            // Invitation email delivery may be retried by an administrator; internal user remains created and audited.
        }
        auditService.record(actor.id(), actor.keycloakSubject(), "USER_INVITED", "USER", saved.getId().toString(), null,
                Map.of("email", email, "platformAdmin", req.platformAdmin()), "Admin invitation");
        return userMapper.toDto(saved);
    }

    @Transactional
    public UserDto updateStatus(CurrentUser actor, UUID userId, UpdateStatusRequest req) {
        AppUser user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        UserStatus target;
        try { target = UserStatus.valueOf(req.status().toUpperCase()); }
        catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Unknown user status."); }
        if (user.getId().equals(actor.id()) && target != UserStatus.ACTIVE) {
            throw ApiException.badRequest(ErrorCodes.INVALID_STATE, "You cannot suspend or deactivate your own account.");
        }
        UserStatus before = user.getStatus();
        keycloak.setEnabled(user.getKeycloakSubject(), target == UserStatus.ACTIVE);
        user.setStatus(target);
        AppUser saved = userRepository.save(user);
        auditService.record(actor.id(), actor.keycloakSubject(), "USER_STATUS_CHANGED", "USER", user.getId().toString(),
                Map.of("status", before.name()), Map.of("status", target.name()), req.reason());
        return userMapper.toDto(saved);
    }

    @Transactional
    public void setPlatformAdmin(CurrentUser actor, UUID userId, SetPlatformAdminRequest req) {
        AppUser user = userRepository.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (user.getId().equals(actor.id()) && !req.platformAdmin()) {
            throw ApiException.badRequest(ErrorCodes.INVALID_STATE, "You cannot remove your own platform administrator role.");
        }
        keycloak.setPlatformAdmin(user.getKeycloakSubject(), req.platformAdmin());
        auditService.record(actor.id(), actor.keycloakSubject(), "PLATFORM_ROLE_CHANGED", "USER", user.getId().toString(),
                null, Map.of("platformAdmin", req.platformAdmin()), req.reason());
    }
}
