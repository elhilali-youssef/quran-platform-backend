package com.example.quranplatform.identity.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.identity.dto.UpdateMeRequest;
import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.mapper.UserMapper;
import com.example.quranplatform.identity.repository.UserRepository;
import com.example.quranplatform.identity.service.IdentityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IdentityServiceImpl implements IdentityService {
    private final UserRepository repository;
    private final AuditService auditService;
    private final UserMapper userMapper;

    @Transactional
    public UserDto updateMe(CurrentUser actor, UpdateMeRequest req) {
        AppUser user = repository.findById(actor.id()).orElseThrow(() -> ApiException.notFound("User"));
        UserDto before = userMapper.toDto(user);
        if (req.fullName() != null && !req.fullName().isBlank()) user.setFullName(req.fullName().trim());
        if (req.phone() != null) user.setPhone(req.phone().trim());
        if (req.preferredLanguage() != null && !req.preferredLanguage().isBlank()) user.setPreferredLanguage(req.preferredLanguage().trim());
        if (req.timezone() != null) {
            try { java.time.ZoneId.of(req.timezone()); } catch (Exception e) { throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Invalid timezone."); }
            user.setTimezone(req.timezone());
        }
        AppUser saved = repository.save(user);
        auditService.record(actor.id(), actor.keycloakSubject(), "PROFILE_UPDATED", "USER", saved.getId().toString(), before, userMapper.toDto(saved), null);
        return userMapper.toDto(saved);
    }

    public UserDto getMe(CurrentUser actor) {
        return repository.findById(actor.id()).map(userMapper::toDto).orElseThrow(() -> ApiException.notFound("User"));
    }
}
