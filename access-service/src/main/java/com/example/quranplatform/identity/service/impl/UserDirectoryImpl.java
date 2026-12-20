package com.example.quranplatform.identity.service.impl;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.entity.UserStatus;
import com.example.quranplatform.identity.repository.UserRepository;
import com.example.quranplatform.identity.service.UserDirectory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserDirectoryImpl implements UserDirectory {
    private final UserRepository repository;

    public boolean exists(UUID userId) { return repository.existsById(userId); }

    public UserSummary get(UUID userId) {
        return repository.findById(userId).map(UserDirectoryImpl::summary).orElse(null);
    }

    public Map<UUID, UserSummary> getSummaries(Collection<UUID> ids) {
        return repository.findAllById(ids.stream().distinct().toList()).stream()
                .map(UserDirectoryImpl::summary)
                .collect(Collectors.toMap(UserSummary::id, Function.identity()));
    }

    public AppUser requireUser(UUID id) {
        return repository.findById(id).orElseThrow(() -> com.example.quranplatform.common.error.ApiException.notFound("User"));
    }

    public List<UserSummary> searchActive(String query, int limit) {
        String normalized = query == null || query.isBlank() ? null : query.trim();
        int size = Math.max(1, Math.min(limit, 20));
        return repository.search(normalized, UserStatus.ACTIVE,
                        PageRequest.of(0, size, Sort.by(Sort.Direction.ASC, "fullName")))
                .getContent().stream().map(UserDirectoryImpl::summary).toList();
    }

    private static UserSummary summary(AppUser u) {
        return new UserSummary(u.getId(), u.getFullName(), u.getEmail(), u.getPreferredLanguage());
    }
}
