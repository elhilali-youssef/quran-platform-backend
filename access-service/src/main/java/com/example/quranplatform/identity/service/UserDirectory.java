package com.example.quranplatform.identity.service;

import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.identity.entity.AppUser;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface UserDirectory {
    boolean exists(UUID userId);
    UserSummary get(UUID userId);
    Map<UUID, UserSummary> getSummaries(Collection<UUID> ids);
    AppUser requireUser(UUID id);

    /** Searches active users by name or email (limited result set for member pickers). */
    List<UserSummary> searchActive(String query, int limit);
}
