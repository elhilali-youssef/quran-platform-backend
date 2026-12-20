package com.example.quranplatform.internal.controller;

import io.swagger.v3.oas.annotations.Hidden;
import com.example.quranplatform.access.client.AccessDtos;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.group.entity.Group;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.group.repository.GroupRepository;
import com.example.quranplatform.group.mapper.GroupMapper;
import com.example.quranplatform.group.service.GroupAccessService;
import com.example.quranplatform.group.service.GroupService;
import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.identity.service.UserDirectory;
import com.example.quranplatform.identity.service.impl.CurrentUserServiceImpl;
import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.entity.UserStatus;
import com.example.quranplatform.identity.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Service-to-service endpoints owned by access-service. They are never exposed publicly:
 * the gateway blocks /internal/** and InternalApiKeyFilter requires the shared API key.
 */
@Hidden
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class AccessInternalController {
    private final CurrentUserServiceImpl currentUserService;
    private final UserDirectory userDirectory;
    private final GroupAccessService groupAccess;
    private final GroupService groupService;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;

    @GetMapping("/stats/users")
    public AccessDtos.UserStats userStats() {
        long total = userRepository.count();
        long active = userRepository.countByStatus(UserStatus.ACTIVE);
        long suspended = userRepository.countByStatus(UserStatus.SUSPENDED);
        long deactivated = userRepository.countByStatus(UserStatus.DEACTIVATED);
        return new AccessDtos.UserStats(total, active, suspended + deactivated);
    }

    @GetMapping("/stats/groups")
    public AccessDtos.GroupStats groupStats() {
        return new AccessDtos.GroupStats(groupRepository.count(), groupRepository.countByStatus(GroupStatus.ACTIVE),
                groupRepository.countByStatus(GroupStatus.ARCHIVED));
    }

    @PostMapping("/users/resolve")
    public AccessDtos.ResolvedUser resolve(@RequestBody AccessDtos.ResolveRequest req) {
        var cu = currentUserService.resolve(req.subject(), req.email(), req.fullName(),
                req.authorities() == null ? Set.of() : req.authorities(), Map.of());
        return new AccessDtos.ResolvedUser(cu.id(), cu.keycloakSubject(), cu.email(), cu.fullName(),
                cu.authorities(), cu.platformAdmin());
    }

    @GetMapping("/users/{id}/exists")
    public boolean exists(@PathVariable UUID id) {
        return userDirectory.exists(id);
    }

    @GetMapping("/users/{id}")
    public UserSummary get(@PathVariable UUID id) {
        UserSummary u = userDirectory.get(id);
        if (u == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return u;
    }

    @GetMapping("/users/{id}/contact")
    public AccessDtos.UserContact contact(@PathVariable UUID id) {
        AppUser u = userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new AccessDtos.UserContact(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getPreferredLanguage(),
                u.getStatus() == UserStatus.ACTIVE);
    }

    @PostMapping("/users/summaries")
    public List<UserSummary> summaries(@RequestBody List<UUID> ids) {
        Map<UUID, UserSummary> map = userDirectory.getSummaries(ids == null ? List.of() : ids);
        return List.copyOf(map.values());
    }

    @GetMapping("/users/search")
    public List<UserSummary> search(@RequestParam(required = false) String query,
                                    @RequestParam(defaultValue = "10") int limit) {
        return userDirectory.searchActive(query, limit);
    }

    @PostMapping("/access/groups/{groupId}/context")
    public AccessDtos.GroupAccessContext context(@PathVariable UUID groupId,
                                                 @RequestBody AccessDtos.GroupAccessQuery query) {
        GroupInfo info = groupService.findInfo(groupId);
        if (info == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var actor = new com.example.quranplatform.common.security.CurrentUser(query.actorId(), "internal", null, null, Set.of(), query.platformAdmin());
        LocalDate date = query.date() == null ? LocalDate.now() : query.date();
        return new AccessDtos.GroupAccessContext(info,
                groupAccess.rolesInGroup(actor, groupId, date),
                groupAccess.canViewGroup(actor, groupId),
                groupAccess.canTeachGroup(actor, groupId),
                groupAccess.canCoordinateGroup(actor, groupId),
                groupAccess.canManageGroup(actor, groupId),
                groupAccess.isActiveStudentInGroup(query.actorId(), groupId, date),
                groupAccess.wasStudentInGroup(query.actorId(), groupId, date),
                groupAccess.hasAnyActiveTeacherRole(query.actorId(), date),
                groupAccess.accessibleGroupIds(actor, date));
    }

    @PostMapping("/access/users/{userId}/groups")
    public AccessDtos.UserGroupAccess groups(@PathVariable UUID userId,
                                             @RequestBody AccessDtos.UserAccessQuery query) {
        var actor = new com.example.quranplatform.common.security.CurrentUser(query.userId(), "internal", null, null, Set.of(), query.platformAdmin());
        LocalDate date = query.date() == null ? LocalDate.now() : query.date();
        return new AccessDtos.UserGroupAccess(groupAccess.hasAnyActiveTeacherRole(userId, date),
                groupAccess.accessibleGroupIds(actor, date));
    }

    @GetMapping("/access/groups/{groupId}/member-ids")
    public AccessDtos.GroupMemberIds memberIds(@PathVariable UUID groupId,
                                               @RequestParam(required = false) String date) {
        LocalDate d = date == null || date.isBlank() ? LocalDate.now() : LocalDate.parse(date);
        return new AccessDtos.GroupMemberIds(groupAccess.activeStudentIds(groupId, d),
                groupAccess.activeResponsibleIds(groupId, d), groupAccess.activeTeacherIds(groupId, d));
    }

    @GetMapping("/access/groups")
    public List<GroupInfo> groups(@RequestParam(required = false) String status) {
        GroupStatus st = status == null || status.isBlank() ? GroupStatus.ACTIVE : GroupStatus.valueOf(status.toUpperCase());
        return groupRepository.findByStatus(st).stream()
                .map(g -> new GroupInfo(g.getId(), g.getName(), g.getTimezone(), g.getStatus())).toList();
    }

    @GetMapping("/access/groups/{groupId}/info")
    public GroupInfo info(@PathVariable UUID groupId) {
        GroupInfo info = groupService.findInfo(groupId);
        if (info == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return info;
    }

    @GetMapping("/access/groups/{groupId}/active")
    public GroupInfo active(@PathVariable UUID groupId) {
        Group g = groupService.requireActiveGroup(groupId);
        return new GroupInfo(g.getId(), g.getName(), g.getTimezone(), g.getStatus());
    }
}
