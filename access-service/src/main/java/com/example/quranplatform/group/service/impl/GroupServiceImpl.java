package com.example.quranplatform.group.service.impl;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.dto.AddMemberRequest;
import com.example.quranplatform.group.dto.AddSubstituteRequest;
import com.example.quranplatform.group.dto.CreateGroupRequest;
import com.example.quranplatform.group.dto.GroupDto;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.group.dto.MemberDto;
import com.example.quranplatform.group.dto.SubstituteDto;
import com.example.quranplatform.group.dto.TransferRequest;
import com.example.quranplatform.group.dto.UpdateGroupRequest;
import com.example.quranplatform.group.dto.UpdateMembershipRequest;
import com.example.quranplatform.group.entity.Group;
import com.example.quranplatform.group.entity.GroupMembership;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.group.entity.MembershipRole;
import com.example.quranplatform.group.entity.MembershipStatus;
import com.example.quranplatform.group.entity.SubstituteTeacherAssignment;
import com.example.quranplatform.group.mapper.GroupMapper;
import com.example.quranplatform.group.repository.GroupMembershipRepository;
import com.example.quranplatform.group.repository.GroupRepository;
import com.example.quranplatform.group.repository.SubstituteTeacherAssignmentRepository;
import com.example.quranplatform.group.service.GroupAccessService;
import com.example.quranplatform.group.service.GroupService;
import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.identity.service.UserDirectory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GroupServiceImpl implements GroupService {
    private final GroupRepository groupRepository;
    private final GroupMembershipRepository membershipRepository;
    private final SubstituteTeacherAssignmentRepository substituteRepository;
    private final GroupAccessService access;
    private final UserDirectory userDirectory;
    private final AuditService auditService;
    private final OutboxService outboxService;
    private final AppProperties properties;
    private final GroupMapper groupMapper;

    private GroupDto toDto(Group g, CurrentUser actor) {
        return new GroupDto(g.getId(), g.getName(), g.getCode(), g.getDescription(), g.getTimezone(), g.getStatus().name(),
                access.rolesInGroup(actor, g.getId(), LocalDate.now()), g.getCreatedAt() == null ? null : g.getCreatedAt().toString());
    }

    @Transactional(readOnly = true)
    public PageResponse<GroupDto> list(CurrentUser actor, GroupStatus status, Pageable pageable) {
        Page<Group> page;
        if (actor.platformAdmin()) {
            page = status == null ? groupRepository.findAll(pageable) : groupRepository.findByStatus(status, pageable);
        } else {
            List<UUID> ids = access.accessibleGroupIds(actor, LocalDate.now());
            if (ids.isEmpty()) return PageResponse.of(Page.empty(pageable));
            page = groupRepository.findByIdIn(ids, pageable);
            if (status != null) {
                var filtered = page.getContent().stream().filter(g -> g.getStatus() == status).toList();
                return PageResponse.slice(filtered.stream().map(g -> toDto(g, actor)).toList(), page.getNumber(), page.getSize(), page.getTotalElements());
            }
        }
        return PageResponse.of(page, page.getContent().stream().map(g -> toDto(g, actor)).toList());
    }

    @Transactional(readOnly = true)
    public GroupDto get(CurrentUser actor, UUID groupId) {
        access.requireCanViewGroup(actor, groupId);
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        return toDto(group, actor);
    }

    @Transactional
    public GroupDto create(CurrentUser actor, CreateGroupRequest req) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        Group group = new Group();
        group.setName(req.name().trim());
        String code = req.code() == null || req.code().isBlank() ? generateCode(req.name()) : req.code().trim();
        if (groupRepository.existsByCodeIgnoreCase(code)) throw ApiException.conflict(ErrorCodes.CONFLICT, "Group code already exists.");
        group.setCode(code);
        group.setDescription(req.description());
        group.setTimezone(validateTimezone(req.timezone() == null ? "Africa/Casablanca" : req.timezone()));
        group.setStatus(GroupStatus.ACTIVE);
        Group saved = groupRepository.save(group);
        auditService.record(actor.id(), actor.keycloakSubject(), "GROUP_CREATED", "GROUP", saved.getId().toString(), null, toDto(saved, actor), null);
        return toDto(saved, actor);
    }

    @Transactional
    public GroupDto update(CurrentUser actor, UUID groupId, UpdateGroupRequest req) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        GroupDto before = toDto(group, actor);
        if (req.name() != null && !req.name().isBlank()) group.setName(req.name().trim());
        if (req.code() != null && !req.code().isBlank()) {
            String code = req.code().trim();
            if (!code.equalsIgnoreCase(group.getCode()) && groupRepository.existsByCodeIgnoreCase(code)) {
                throw ApiException.conflict(ErrorCodes.CONFLICT, "Group code already exists.");
            }
            group.setCode(code);
        }
        if (req.description() != null) group.setDescription(req.description());
        if (req.timezone() != null && !req.timezone().isBlank()) group.setTimezone(validateTimezone(req.timezone()));
        Group saved = groupRepository.save(group);
        auditService.record(actor.id(), actor.keycloakSubject(), "GROUP_UPDATED", "GROUP", groupId.toString(), before, toDto(saved, actor), null);
        return toDto(saved, actor);
    }

    @Transactional
    public GroupDto archive(CurrentUser actor, UUID groupId) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        group.setStatus(GroupStatus.ARCHIVED);
        Group saved = groupRepository.save(group);
        auditService.record(actor.id(), actor.keycloakSubject(), "GROUP_ARCHIVED", "GROUP", groupId.toString(), "ACTIVE", "ARCHIVED", null);
        return toDto(saved, actor);
    }

    @Transactional
    public GroupDto reactivate(CurrentUser actor, UUID groupId) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Platform administrator access is required.");
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        group.setStatus(GroupStatus.ACTIVE);
        Group saved = groupRepository.save(group);
        auditService.record(actor.id(), actor.keycloakSubject(), "GROUP_REACTIVATED", "GROUP", groupId.toString(), "ARCHIVED", "ACTIVE", null);
        return toDto(saved, actor);
    }

    @Transactional(readOnly = true)
    public List<MemberDto> members(CurrentUser actor, UUID groupId, boolean includeHistory) {
        groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        if (!access.canManageGroup(actor, groupId) && !access.canTeachGroup(actor, groupId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You are not allowed to view this group's roster.");
        }
        List<GroupMembership> list = membershipRepository.findByGroupIdOrderByCreatedAtAsc(groupId).stream()
                .filter(m -> includeHistory || m.getStatus() == MembershipStatus.ACTIVE)
                .toList();
        Map<UUID, UserSummary> users = userDirectory.getSummaries(list.stream().map(GroupMembership::getUserId).toList());
        return list.stream().map(m -> toMemberDto(m, users)).toList();
    }

    @Transactional(readOnly = true)
    public List<UserSummary> memberCandidates(CurrentUser actor, UUID groupId, String query) {
        access.requireCanManageGroup(actor, groupId);
        return userDirectory.searchActive(query, 10);
    }

    @Transactional
    public MemberDto addMember(CurrentUser actor, UUID groupId, AddMemberRequest req) {
        Group group = access.requireCanManageGroup(actor, groupId);
        if (!userDirectory.exists(req.userId())) throw ApiException.notFound("User");
        LocalDate from = req.validFrom() == null ? LocalDate.now() : req.validFrom();
        LocalDate until = req.validUntil();
        if (until != null && until.isBefore(from)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "validUntil must not be before validFrom.");
        if (req.role() == MembershipRole.STUDENT) {
            if (until != null) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "An active student membership must not have validUntil. Use membership end or transfer instead.");
            }
            List<GroupMembership> activeStudents = membershipRepository.findEffective(req.userId(), MembershipRole.STUDENT, MembershipStatus.ACTIVE, LocalDate.now());
            if (!activeStudents.isEmpty()) {
                throw ApiException.conflict(ErrorCodes.MEMBERSHIP_CONFLICT,
                        "This user already has an active student membership. A student can belong to at most one active group.");
            }
        }
        ensureNoOverlap(groupId, req.userId(), req.role(), from, until);
        GroupMembership m = new GroupMembership();
        m.setGroupId(groupId);
        m.setUserId(req.userId());
        m.setRole(req.role());
        m.setStatus(MembershipStatus.ACTIVE);
        m.setValidFrom(from);
        m.setValidUntil(until);
        m.setCreatedBy(actor.id());
        GroupMembership saved = membershipRepository.saveAndFlush(m);
        Map<UUID, UserSummary> users = userDirectory.getSummaries(List.of(saved.getUserId()));
        MemberDto dto = toMemberDto(saved, users);
        auditService.record(actor.id(), actor.keycloakSubject(), "MEMBERSHIP_ADDED", "GROUP_MEMBERSHIP", saved.getId().toString(), null, dto, null);
        publishMembershipEvent(saved, "ADDED", group);
        return dto;
    }

    @Transactional
    public MemberDto updateMembership(CurrentUser actor, UUID groupId, UUID membershipId, UpdateMembershipRequest req) {
        access.requireCanManageGroup(actor, groupId);
        GroupMembership m = membershipRepository.findById(membershipId).orElseThrow(() -> ApiException.notFound("Membership"));
        if (!m.getGroupId().equals(groupId)) throw ApiException.notFound("Membership");
        MemberDto before = toMemberDto(m, userDirectory.getSummaries(List.of(m.getUserId())));
        if (req.status() != null) {
            if (req.status() == MembershipStatus.ACTIVE && m.getStatus() != MembershipStatus.ACTIVE) {
                if (m.getRole() == MembershipRole.STUDENT) {
                    var current = membershipRepository.findEffective(m.getUserId(), MembershipRole.STUDENT, MembershipStatus.ACTIVE, LocalDate.now());
                    if (current.stream().anyMatch(x -> !x.getId().equals(m.getId()))) {
                        throw ApiException.conflict(ErrorCodes.MEMBERSHIP_CONFLICT, "This user already has another active student membership.");
                    }
                }
                m.setStatus(MembershipStatus.ACTIVE);
                if (req.validUntil() != null) m.setValidUntil(req.validUntil());
            } else if (req.status() == MembershipStatus.ENDED) {
                LocalDate end = req.validUntil() == null ? LocalDate.now() : req.validUntil();
                if (end.isBefore(m.getValidFrom())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "End date is before membership start.");
                m.setStatus(MembershipStatus.ENDED);
                m.setValidUntil(end);
            } else if (req.status() == MembershipStatus.SUSPENDED) {
                m.setStatus(MembershipStatus.SUSPENDED);
            }
        }
        if (req.validUntil() != null && req.status() == null) {
            if (req.validUntil().isBefore(m.getValidFrom())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "validUntil is before validFrom.");
            if (m.getRole() == MembershipRole.STUDENT && m.getStatus() == MembershipStatus.ACTIVE) {
                m.setStatus(MembershipStatus.ENDED);
            }
            m.setValidUntil(req.validUntil());
        }
        if (m.getRole() == MembershipRole.STUDENT && m.getStatus() == MembershipStatus.ACTIVE) {
            m.setValidUntil(null);
        }
        GroupMembership saved = membershipRepository.saveAndFlush(m);
        MemberDto after = toMemberDto(saved, userDirectory.getSummaries(List.of(saved.getUserId())));
        auditService.record(actor.id(), actor.keycloakSubject(), "MEMBERSHIP_UPDATED", "GROUP_MEMBERSHIP", saved.getId().toString(), before, after, req.reason());
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        publishMembershipEvent(saved, "UPDATED", group);
        return after;
    }

    @Transactional
    public MemberDto endMembership(CurrentUser actor, UUID groupId, UUID membershipId, LocalDate endDate) {
        access.requireCanManageGroup(actor, groupId);
        GroupMembership m = membershipRepository.findById(membershipId).orElseThrow(() -> ApiException.notFound("Membership"));
        if (!m.getGroupId().equals(groupId)) throw ApiException.notFound("Membership");
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        if (end.isBefore(m.getValidFrom())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "End date is before membership start.");
        MemberDto before = toMemberDto(m, userDirectory.getSummaries(List.of(m.getUserId())));
        m.setStatus(MembershipStatus.ENDED);
        m.setValidUntil(end);
        GroupMembership saved = membershipRepository.saveAndFlush(m);
        MemberDto after = toMemberDto(saved, userDirectory.getSummaries(List.of(saved.getUserId())));
        auditService.record(actor.id(), actor.keycloakSubject(), "MEMBERSHIP_ENDED", "GROUP_MEMBERSHIP", saved.getId().toString(), before, after, null);
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        publishMembershipEvent(saved, "ENDED", group);
        return after;
    }

    @Transactional
    public MemberDto transferStudent(CurrentUser actor, UUID sourceGroupId, UUID membershipId, TransferRequest req) {
        access.requireCanManageGroup(actor, sourceGroupId);
        Group target = access.requireCanManageGroup(actor, req.targetGroupId());
        if (sourceGroupId.equals(req.targetGroupId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Target group must differ from the current group.");
        GroupMembership current = membershipRepository.findById(membershipId).orElseThrow(() -> ApiException.notFound("Membership"));
        if (!current.getGroupId().equals(sourceGroupId) || current.getRole() != MembershipRole.STUDENT) throw ApiException.notFound("Student membership");
        if (current.getStatus() != MembershipStatus.ACTIVE) throw ApiException.conflict(ErrorCodes.INVALID_STATE, "Only an active student membership can be transferred.");
        LocalDate effective = req.effectiveDate() == null ? LocalDate.now() : req.effectiveDate();
        if (effective.isBefore(current.getValidFrom())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Transfer date is before membership start.");
        MemberDto before = toMemberDto(current, userDirectory.getSummaries(List.of(current.getUserId())));
        LocalDate newStart;
        if (effective.isAfter(current.getValidFrom())) {
            current.setValidUntil(effective.minusDays(1));
            newStart = effective;
        } else {
            current.setValidUntil(effective);
            newStart = effective.plusDays(1);
        }
        current.setStatus(MembershipStatus.ENDED);
        membershipRepository.saveAndFlush(current);

        GroupMembership targetMembership = new GroupMembership();
        targetMembership.setGroupId(target.getId());
        targetMembership.setUserId(current.getUserId());
        targetMembership.setRole(MembershipRole.STUDENT);
        targetMembership.setStatus(MembershipStatus.ACTIVE);
        targetMembership.setValidFrom(newStart);
        targetMembership.setValidUntil(null);
        targetMembership.setCreatedBy(actor.id());
        GroupMembership saved = membershipRepository.saveAndFlush(targetMembership);
        MemberDto after = toMemberDto(saved, userDirectory.getSummaries(List.of(saved.getUserId())));
        auditService.record(actor.id(), actor.keycloakSubject(), "STUDENT_TRANSFERRED", "GROUP_MEMBERSHIP", saved.getId().toString(),
                Map.of("fromGroupId", sourceGroupId, "fromMembership", before), Map.of("toGroupId", target.getId(), "toMembership", after), req.reason());
        publishMembershipEvent(current, "TRANSFERRED_OUT", groupRepository.findById(sourceGroupId).orElseThrow(() -> ApiException.notFound("Group")));
        publishMembershipEvent(saved, "TRANSFERRED_IN", target);
        return after;
    }

    @Transactional(readOnly = true)
    public List<SubstituteDto> substitutes(CurrentUser actor, UUID groupId) {
        access.requireCanViewGroup(actor, groupId);
        if (!access.canManageGroup(actor, groupId) && !access.canTeachGroup(actor, groupId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Not allowed to view substitute teachers.");
        }
        List<SubstituteTeacherAssignment> list = substituteRepository.findByGroupIdOrderByCreatedAtAsc(groupId);
        Map<UUID, UserSummary> users = userDirectory.getSummaries(list.stream().map(SubstituteTeacherAssignment::getUserId).toList());
        return list.stream().map(s -> toSubstituteDto(s, users)).toList();
    }

    @Transactional
    public SubstituteDto addSubstitute(CurrentUser actor, UUID groupId, AddSubstituteRequest req) {
        access.requireCanManageGroup(actor, groupId);
        if (!userDirectory.exists(req.userId())) throw ApiException.notFound("User");
        if (req.validUntil().isBefore(req.validFrom())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "validUntil must not be before validFrom.");
        boolean overlaps = substituteRepository.findByGroupIdOrderByCreatedAtAsc(groupId).stream()
                .anyMatch(s -> s.getUserId().equals(req.userId()) && !s.getValidUntil().isBefore(req.validFrom()) && !s.getValidFrom().isAfter(req.validUntil()));
        if (overlaps) throw ApiException.conflict(ErrorCodes.CONFLICT, "An overlapping substitute assignment already exists.");
        SubstituteTeacherAssignment s = new SubstituteTeacherAssignment();
        s.setGroupId(groupId);
        s.setUserId(req.userId());
        s.setValidFrom(req.validFrom());
        s.setValidUntil(req.validUntil());
        s.setCreatedBy(actor.id());
        SubstituteTeacherAssignment saved = substituteRepository.save(s);
        SubstituteDto dto = toSubstituteDto(saved, userDirectory.getSummaries(List.of(saved.getUserId())));
        auditService.record(actor.id(), actor.keycloakSubject(), "SUBSTITUTE_ASSIGNED", "GROUP", groupId.toString(), null, dto, null);
        return dto;
    }

    @Transactional
    public void removeSubstitute(CurrentUser actor, UUID groupId, UUID substituteId) {
        access.requireCanManageGroup(actor, groupId);
        SubstituteTeacherAssignment s = substituteRepository.findById(substituteId).orElseThrow(() -> ApiException.notFound("Substitute assignment"));
        if (!s.getGroupId().equals(groupId)) throw ApiException.notFound("Substitute assignment");
        SubstituteDto before = toSubstituteDto(s, userDirectory.getSummaries(List.of(s.getUserId())));
        substituteRepository.delete(s);
        auditService.record(actor.id(), actor.keycloakSubject(), "SUBSTITUTE_REMOVED", "GROUP", groupId.toString(), before, null, null);
    }

    @Transactional(readOnly = true)
    public GroupInfo findInfo(UUID groupId) {
        return groupRepository.findById(groupId).map(groupMapper::toInfo).orElse(null);
    }

    @Transactional(readOnly = true)
    public Group requireActiveGroup(UUID groupId) {
        Group group = groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group"));
        if (group.getStatus() == GroupStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived groups cannot receive new sessions.");
        }
        return group;
    }

    private String requireGroupTimezone(UUID groupId) {
        return groupRepository.findById(groupId).orElseThrow(() -> ApiException.notFound("Group")).getTimezone();
    }

    private void ensureNoOverlap(UUID groupId, UUID userId, MembershipRole role, LocalDate from, LocalDate until) {
        for (GroupMembership m : membershipRepository.findByGroupIdAndStatus(groupId, MembershipStatus.ACTIVE)) {
            if (!m.getUserId().equals(userId) || m.getRole() != role) continue;
            boolean existingCoversFrom = (m.getValidUntil() == null || !from.isAfter(m.getValidUntil()));
            boolean newCoversExistingStart = (until == null || !m.getValidFrom().isAfter(until));
            if (existingCoversFrom && newCoversExistingStart) {
                throw ApiException.conflict(ErrorCodes.CONFLICT, "An overlapping active membership already exists for this user and role in the group.");
            }
        }
    }

    private void publishMembershipEvent(GroupMembership m, String change, Group group) {
        outboxService.record("GROUP_MEMBERSHIP", m.getId().toString(), DomainEventType.MEMBERSHIP_CHANGED.name(),
                Map.of("groupId", group.getId().toString(), "groupName", group.getName(), "userId", m.getUserId().toString(),
                        "role", m.getRole().name(), "change", change), "membership:" + m.getId() + ":" + change + ":" + UUID.randomUUID());
    }

    private MemberDto toMemberDto(GroupMembership m, Map<UUID, UserSummary> users) {
        var u = users.get(m.getUserId());
        return new MemberDto(m.getId(), m.getGroupId(), m.getUserId(), u == null ? "Unknown user" : u.fullName(),
                u == null ? null : u.email(), m.getRole().name(), m.getStatus().name(), m.getValidFrom(), m.getValidUntil(),
                m.getCreatedBy(), m.getCreatedAt() == null ? null : m.getCreatedAt().toString());
    }

    private SubstituteDto toSubstituteDto(SubstituteTeacherAssignment s, Map<UUID, UserSummary> users) {
        var u = users.get(s.getUserId());
        return new SubstituteDto(s.getId(), s.getGroupId(), s.getUserId(), u == null ? "Unknown user" : u.fullName(),
                u == null ? null : u.email(), s.getValidFrom(), s.getValidUntil(), s.getCreatedBy());
    }

    private String validateTimezone(String tz) {
        try { return ZoneId.of(tz).getId(); }
        catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Invalid IANA timezone."); }
    }

    private String generateCode(String name) {
        String base = name.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        if (base.isBlank()) base = "group";
        base = base.substring(0, Math.min(40, base.length()));
        String candidate = base;
        int i = 2;
        while (groupRepository.existsByCodeIgnoreCase(candidate)) candidate = base + "-" + i++;
        return candidate;
    }
}
