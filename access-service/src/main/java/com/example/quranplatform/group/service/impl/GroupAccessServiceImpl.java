package com.example.quranplatform.group.service.impl;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.entity.Group;
import com.example.quranplatform.group.entity.GroupMembership;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.group.entity.MembershipRole;
import com.example.quranplatform.group.repository.GroupMembershipRepository;
import com.example.quranplatform.group.repository.GroupRepository;
import com.example.quranplatform.group.repository.SubstituteTeacherAssignmentRepository;
import com.example.quranplatform.group.service.GroupAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GroupAccessServiceImpl implements GroupAccessService {
    private final GroupRepository groupRepository;
    private final GroupMembershipRepository membershipRepository;
    private final SubstituteTeacherAssignmentRepository substituteRepository;
    private final AppProperties properties;

    private boolean isPlatformAdmin(CurrentUser user) {
        return user.platformAdmin();
    }

    @Transactional(readOnly = true)
    public Set<String> rolesInGroup(CurrentUser user, UUID groupId, LocalDate date) {
        Set<String> roles = new LinkedHashSet<>();
        if (isPlatformAdmin(user)) {
            roles.add("ADMIN");
            return roles;
        }
        membershipRepository.findCurrentByUserId(user.id(), date).stream()
                .filter(m -> m.getGroupId().equals(groupId))
                .forEach(m -> roles.add(m.getRole().name()));
        if (substituteRepository.existsActive(groupId, user.id(), date)) roles.add("SUBSTITUTE_TEACHER");
        return roles;
    }

    @Transactional(readOnly = true)
    public boolean canViewGroup(CurrentUser user, UUID groupId) {
        if (isPlatformAdmin(user)) return groupRepository.existsById(groupId);
        LocalDate today = LocalDate.now();
        return !rolesInGroup(user, groupId, today).isEmpty();
    }

    @Transactional(readOnly = true)
    public boolean canTeachGroup(CurrentUser user, UUID groupId) {
        if (isPlatformAdmin(user)) return true;
        LocalDate today = LocalDate.now();
        return membershipRepository.existsActive(groupId, user.id(), MembershipRole.TEACHER, today)
                || substituteRepository.existsActive(groupId, user.id(), today);
    }

    @Transactional(readOnly = true)
    public boolean canCoordinateGroup(CurrentUser user, UUID groupId) {
        if (isPlatformAdmin(user)) return true;
        return membershipRepository.existsActive(groupId, user.id(), MembershipRole.RESPONSIBLE, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public boolean canManageGroup(CurrentUser user, UUID groupId) {
        if (canCoordinateGroup(user, groupId)) return true;
        return properties.getPolicy().isTeacherCanManageMemberships() && canTeachGroup(user, groupId);
    }

    @Transactional(readOnly = true)
    public boolean isActiveStudentInGroup(UUID userId, UUID groupId, LocalDate date) {
        return membershipRepository.existsActive(groupId, userId, MembershipRole.STUDENT, date);
    }

    @Transactional(readOnly = true)
    public boolean wasStudentInGroup(UUID userId, UUID groupId, LocalDate date) {
        return membershipRepository.existedAtDate(groupId, userId, MembershipRole.STUDENT, date);
    }

    @Transactional(readOnly = true)
    public boolean hasAnyActiveTeacherRole(UUID userId, LocalDate date) {
        return !membershipRepository.findActiveForUser(userId, MembershipRole.TEACHER, date).isEmpty();
    }

    @Transactional(readOnly = true)
    private boolean hasAnyActiveResponsibleRole(UUID userId, LocalDate date) {
        return !membershipRepository.findActiveForUser(userId, MembershipRole.RESPONSIBLE, date).isEmpty();
    }

    @Transactional(readOnly = true)
    public List<UUID> accessibleGroupIds(CurrentUser user, LocalDate date) {
        if (isPlatformAdmin(user)) return groupRepository.findAll().stream().map(Group::getId).toList();
        Set<UUID> ids = new LinkedHashSet<>();
        ids.addAll(membershipRepository.findActiveGroupIds(user.id(), date));
        ids.addAll(substituteRepository.findActiveGroupIds(user.id(), date));
        return List.copyOf(ids);
    }

    @Transactional(readOnly = true)
    public List<UUID> activeStudentIds(UUID groupId, LocalDate date) {
        return membershipRepository.findActiveInGroup(groupId, MembershipRole.STUDENT, date).stream()
                .map(GroupMembership::getUserId).distinct().toList();
    }

    @Transactional(readOnly = true)
    public List<UUID> activeResponsibleIds(UUID groupId, LocalDate date) {
        return membershipRepository.findActiveInGroup(groupId, MembershipRole.RESPONSIBLE, date).stream()
                .map(GroupMembership::getUserId).distinct().toList();
    }

    @Transactional(readOnly = true)
    public List<UUID> activeTeacherIds(UUID groupId, LocalDate date) {
        return membershipRepository.findActiveInGroup(groupId, MembershipRole.TEACHER, date).stream()
                .map(GroupMembership::getUserId).distinct().toList();
    }

    @Transactional(readOnly = true)
    public void requireCanViewGroup(CurrentUser user, UUID groupId) {
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        if (!canViewGroup(user, groupId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this group.");
        }
    }

    @Transactional(readOnly = true)
    public Group requireCanTeachGroup(CurrentUser user, UUID groupId) {
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        if (!canTeachGroup(user, groupId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Teacher access to this group is required.");
        }
        return group;
    }

    @Transactional(readOnly = true)
    private Group requireCanCoordinateGroup(CurrentUser user, UUID groupId) {
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        if (!canCoordinateGroup(user, groupId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Coordinator access to this group is required.");
        }
        return group;
    }

    @Transactional(readOnly = true)
    public Group requireCanManageGroup(CurrentUser user, UUID groupId) {
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        if (!canManageGroup(user, groupId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You are not allowed to manage this group.");
        }
        if (group.getStatus() == GroupStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This group is archived.");
        }
        return group;
    }
}
