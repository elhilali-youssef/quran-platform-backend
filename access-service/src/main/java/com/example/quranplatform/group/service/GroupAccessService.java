package com.example.quranplatform.group.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.entity.Group;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface GroupAccessService {
    Set<String> rolesInGroup(CurrentUser user, UUID groupId, LocalDate date);
    boolean canViewGroup(CurrentUser user, UUID groupId);
    boolean canTeachGroup(CurrentUser user, UUID groupId);
    boolean canCoordinateGroup(CurrentUser user, UUID groupId);
    boolean canManageGroup(CurrentUser user, UUID groupId);
    boolean isActiveStudentInGroup(UUID userId, UUID groupId, LocalDate date);
    boolean wasStudentInGroup(UUID userId, UUID groupId, LocalDate date);
    boolean hasAnyActiveTeacherRole(UUID userId, LocalDate date);
    List<UUID> accessibleGroupIds(CurrentUser user, LocalDate date);
    List<UUID> activeStudentIds(UUID groupId, LocalDate date);
    List<UUID> activeResponsibleIds(UUID groupId, LocalDate date);
    List<UUID> activeTeacherIds(UUID groupId, LocalDate date);
    void requireCanViewGroup(CurrentUser user, UUID groupId);
    Group requireCanTeachGroup(CurrentUser user, UUID groupId);
    Group requireCanManageGroup(CurrentUser user, UUID groupId);
}
