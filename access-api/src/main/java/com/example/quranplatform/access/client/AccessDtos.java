package com.example.quranplatform.access.client;

import com.example.quranplatform.group.dto.GroupInfo;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class AccessDtos {
    private AccessDtos() {}

    public record ResolveRequest(String subject, String email, String fullName, Set<String> authorities) {}
    public record ResolvedUser(UUID id, String subject, String email, String fullName, Set<String> authorities, boolean platformAdmin) {}
    public record UserContact(UUID id, String fullName, String email, String phone, String preferredLanguage, boolean active) {}
    public record GroupAccessQuery(UUID actorId, boolean platformAdmin, LocalDate date) {}
    public record GroupAccessContext(GroupInfo group, Set<String> roles, boolean canView, boolean canTeach,
                                     boolean canCoordinate, boolean canManage, boolean activeStudent, boolean wasStudent,
                                     boolean hasAnyActiveTeacherRole, List<UUID> accessibleGroupIds) {}
    public record GroupMemberIds(List<UUID> studentIds, List<UUID> responsibleIds, List<UUID> teacherIds) {}
    public record UserAccessQuery(UUID userId, boolean platformAdmin, LocalDate date) {}
    public record UserGroupAccess(boolean hasAnyActiveTeacherRole, List<UUID> accessibleGroupIds) {}
    public record UserStats(long total, long active, long inactive) {}
    public record GroupStats(long total, long active, long archived) {}
}
