package com.example.quranplatform.access.client;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.identity.dto.UserSummary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * HTTP client for access-service (identity + group membership/access) internal APIs.
 */
@Component
public class AccessInternalClient {
    private final InternalClient http;
    private final AppProperties properties;

    public AccessInternalClient(InternalClient http, AppProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    private String base() { return properties.getClients().getAccessUrl(); }

    public AccessDtos.ResolvedUser resolveUser(AccessDtos.ResolveRequest request) {
        return http.post(base(), "/internal/v1/users/resolve", request, AccessDtos.ResolvedUser.class);
    }

    public boolean userExists(UUID userId) {
        try {
            return http.get(base(), "/internal/v1/users/" + userId + "/exists", Boolean.class) == Boolean.TRUE;
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return false;
            throw e;
        }
    }

    public UserSummary getUser(UUID userId) {
        try {
            return http.get(base(), "/internal/v1/users/" + userId, UserSummary.class);
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return null;
            throw e;
        }
    }

    public AccessDtos.UserStats userStats() {
        return http.get(base(), "/internal/v1/stats/users", AccessDtos.UserStats.class);
    }

    public AccessDtos.GroupStats groupStats() {
        return http.get(base(), "/internal/v1/stats/groups", AccessDtos.GroupStats.class);
    }

    public AccessDtos.UserContact getContact(UUID userId) {
        try {
            return http.get(base(), "/internal/v1/users/" + userId + "/contact", AccessDtos.UserContact.class);
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return null;
            throw e;
        }
    }

    public UserSummary requireUser(UUID userId) {
        UserSummary u = getUser(userId);
        if (u == null) throw ApiException.notFound("User");
        return u;
    }

    public Map<UUID, UserSummary> getSummaries(Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) return Map.of();
        List<UUID> payload = ids.stream().distinct().toList();
        UserSummary[] arr = http.post(base(), "/internal/v1/users/summaries", payload, UserSummary[].class);
        Map<UUID, UserSummary> result = new LinkedHashMap<>();
        if (arr != null) for (UserSummary u : arr) result.put(u.id(), u);
        return result;
    }

    public List<UserSummary> searchActive(String query, int limit) {
        String q = java.net.URLEncoder.encode(query == null ? "" : query, java.nio.charset.StandardCharsets.UTF_8);
        UserSummary[] arr = http.get(base(), "/internal/v1/users/search?query=" + q + "&limit=" + limit, UserSummary[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    private AccessDtos.GroupAccessContext context(UUID actorId, boolean platformAdmin, UUID groupId, LocalDate date) {
        return http.post(base(), "/internal/v1/access/groups/" + groupId + "/context",
                new AccessDtos.GroupAccessQuery(actorId, platformAdmin, date == null ? LocalDate.now() : date),
                AccessDtos.GroupAccessContext.class);
    }

    private AccessDtos.GroupAccessContext context(CurrentUser actor, UUID groupId, LocalDate date) {
        return context(actor.id(), actor.platformAdmin(), groupId, date);
    }

    public GroupInfo findInfo(UUID groupId) {
        try {
            return http.get(base(), "/internal/v1/access/groups/" + groupId + "/info", GroupInfo.class);
        } catch (ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return null;
            throw e;
        }
    }

    public GroupInfo requireActiveGroup(UUID groupId) {
        return http.get(base(), "/internal/v1/access/groups/" + groupId + "/active", GroupInfo.class);
    }

    public List<GroupInfo> groupsByStatus(String status) {
        String s = java.net.URLEncoder.encode(status == null ? "ACTIVE" : status, java.nio.charset.StandardCharsets.UTF_8);
        GroupInfo[] arr = http.get(base(), "/internal/v1/access/groups?status=" + s, GroupInfo[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<GroupInfo> activeGroups() { return groupsByStatus("ACTIVE"); }

    public Set<String> rolesInGroup(CurrentUser user, UUID groupId, LocalDate date) {
        return context(user, groupId, date).roles();
    }
    public boolean canViewGroup(CurrentUser user, UUID groupId) {
        return context(user, groupId, LocalDate.now()).canView();
    }
    public boolean canTeachGroup(CurrentUser user, UUID groupId) {
        return context(user, groupId, LocalDate.now()).canTeach();
    }
    public boolean canCoordinateGroup(CurrentUser user, UUID groupId) {
        return context(user, groupId, LocalDate.now()).canCoordinate();
    }
    public boolean canManageGroup(CurrentUser user, UUID groupId) {
        return context(user, groupId, LocalDate.now()).canManage();
    }
    public boolean isActiveStudentInGroup(UUID userId, UUID groupId, LocalDate date) {
        return context(userId, false, groupId, date).activeStudent();
    }
    public boolean wasStudentInGroup(UUID userId, UUID groupId, LocalDate date) {
        return context(userId, false, groupId, date).wasStudent();
    }
    public boolean hasAnyActiveTeacherRole(UUID userId, LocalDate date) {
        AccessDtos.UserGroupAccess access = http.post(base(), "/internal/v1/access/users/" + userId + "/groups",
                new AccessDtos.UserAccessQuery(userId, false, date == null ? LocalDate.now() : date),
                AccessDtos.UserGroupAccess.class);
        return access.hasAnyActiveTeacherRole();
    }
    public List<UUID> accessibleGroupIds(CurrentUser user, LocalDate date) {
        AccessDtos.UserGroupAccess access = http.post(base(), "/internal/v1/access/users/" + user.id() + "/groups",
                new AccessDtos.UserAccessQuery(user.id(), user.platformAdmin(), date == null ? LocalDate.now() : date),
                AccessDtos.UserGroupAccess.class);
        return access.accessibleGroupIds() == null ? List.of() : access.accessibleGroupIds();
    }
    private AccessDtos.GroupMemberIds memberIds(UUID groupId, LocalDate date) {
        return http.get(base(), "/internal/v1/access/groups/" + groupId + "/member-ids?date=" + (date == null ? LocalDate.now() : date),
                AccessDtos.GroupMemberIds.class);
    }
    public List<UUID> activeStudentIds(UUID groupId, LocalDate date) { return memberIds(groupId, date).studentIds(); }
    public List<UUID> activeResponsibleIds(UUID groupId, LocalDate date) { return memberIds(groupId, date).responsibleIds(); }
    public List<UUID> activeTeacherIds(UUID groupId, LocalDate date) { return memberIds(groupId, date).teacherIds(); }

    public void requireCanViewGroup(CurrentUser user, UUID groupId) {
        AccessDtos.GroupAccessContext c = context(user, groupId, LocalDate.now());
        if (!c.canView()) throw new ApiException(HttpStatus.FORBIDDEN,
                com.example.quranplatform.common.error.ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this group.");
    }
    public GroupInfo requireCanTeachGroup(CurrentUser user, UUID groupId) {
        AccessDtos.GroupAccessContext c = context(user, groupId, LocalDate.now());
        if (!c.canTeach()) throw new ApiException(HttpStatus.FORBIDDEN,
                com.example.quranplatform.common.error.ErrorCodes.GROUP_ACCESS_DENIED, "Teacher access to this group is required.");
        return c.group();
    }
    public GroupInfo requireCanManageGroup(CurrentUser user, UUID groupId) {
        AccessDtos.GroupAccessContext c = context(user, groupId, LocalDate.now());
        if (!c.canManage()) throw new ApiException(HttpStatus.FORBIDDEN,
                com.example.quranplatform.common.error.ErrorCodes.GROUP_ACCESS_DENIED, "You are not allowed to manage this group.");
        if (c.group() != null && "ARCHIVED".equals(c.group().status() == null ? null : c.group().status().name())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    com.example.quranplatform.common.error.ErrorCodes.INVALID_STATE, "This group is archived.");
        }
        return c.group();
    }
}
