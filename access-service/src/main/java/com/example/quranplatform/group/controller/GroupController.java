package com.example.quranplatform.group.controller;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.group.dto.AddMemberRequest;
import com.example.quranplatform.group.dto.AddSubstituteRequest;
import com.example.quranplatform.group.dto.CreateGroupRequest;
import com.example.quranplatform.group.dto.GroupDto;
import com.example.quranplatform.group.dto.MemberDto;
import com.example.quranplatform.group.dto.SubstituteDto;
import com.example.quranplatform.group.dto.TransferRequest;
import com.example.quranplatform.group.dto.UpdateGroupRequest;
import com.example.quranplatform.group.dto.UpdateMembershipRequest;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.group.service.GroupService;
import com.example.quranplatform.identity.dto.UserSummary;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
@Tag(name = "Groups & memberships")
public class GroupController {
    private final GroupService service;
    private final CurrentUserService currentUserService;

    @GetMapping
    public PageResponse<GroupDto> list(@RequestParam(required = false) GroupStatus status,
                                                    @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return service.list(currentUserService.requireCurrentUser(), status, pageable);
    }

    @PostMapping
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public GroupDto create(@Valid @RequestBody CreateGroupRequest request) {
        return service.create(currentUserService.requireCurrentUser(), request);
    }

    @GetMapping("/{groupId}")
    public GroupDto get(@PathVariable UUID groupId) {
        return service.get(currentUserService.requireCurrentUser(), groupId);
    }

    @PatchMapping("/{groupId}")
    public GroupDto update(@PathVariable UUID groupId, @Valid @RequestBody UpdateGroupRequest request) {
        return service.update(currentUserService.requireCurrentUser(), groupId, request);
    }

    @PostMapping("/{groupId}/archive")
    public GroupDto archive(@PathVariable UUID groupId) {
        return service.archive(currentUserService.requireCurrentUser(), groupId);
    }

    @PostMapping("/{groupId}/reactivate")
    public GroupDto reactivate(@PathVariable UUID groupId) {
        return service.reactivate(currentUserService.requireCurrentUser(), groupId);
    }

    @GetMapping("/{groupId}/members")
    public List<MemberDto> members(@PathVariable UUID groupId,
                                                @RequestParam(defaultValue = "false") boolean includeHistory) {
        return service.members(currentUserService.requireCurrentUser(), groupId, includeHistory);
    }

    @GetMapping("/{groupId}/member-candidates")
    public List<UserSummary> memberCandidates(@PathVariable UUID groupId, @RequestParam(required = false) String q) {
        return service.memberCandidates(currentUserService.requireCurrentUser(), groupId, q);
    }

    @PostMapping("/{groupId}/members")
    public MemberDto addMember(@PathVariable UUID groupId, @Valid @RequestBody AddMemberRequest request) {
        return service.addMember(currentUserService.requireCurrentUser(), groupId, request);
    }

    @PatchMapping("/{groupId}/members/{membershipId}")
    public MemberDto updateMembership(@PathVariable UUID groupId, @PathVariable UUID membershipId,
                                                   @Valid @RequestBody UpdateMembershipRequest request) {
        return service.updateMembership(currentUserService.requireCurrentUser(), groupId, membershipId, request);
    }

    @DeleteMapping("/{groupId}/members/{membershipId}")
    public MemberDto endMembership(@PathVariable UUID groupId, @PathVariable UUID membershipId,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return service.endMembership(currentUserService.requireCurrentUser(), groupId, membershipId, endDate);
    }

    @PostMapping("/{groupId}/members/{membershipId}/transfer")
    public MemberDto transferStudent(@PathVariable UUID groupId, @PathVariable UUID membershipId,
                                                  @Valid @RequestBody TransferRequest request) {
        return service.transferStudent(currentUserService.requireCurrentUser(), groupId, membershipId, request);
    }

    @GetMapping("/{groupId}/substitutes")
    public List<SubstituteDto> substitutes(@PathVariable UUID groupId) {
        return service.substitutes(currentUserService.requireCurrentUser(), groupId);
    }

    @PostMapping("/{groupId}/substitutes")
    public SubstituteDto addSubstitute(@PathVariable UUID groupId, @Valid @RequestBody AddSubstituteRequest request) {
        return service.addSubstitute(currentUserService.requireCurrentUser(), groupId, request);
    }

    @DeleteMapping("/{groupId}/substitutes/{substituteId}")
    public void removeSubstitute(@PathVariable UUID groupId, @PathVariable UUID substituteId) {
        service.removeSubstitute(currentUserService.requireCurrentUser(), groupId, substituteId);
    }
}
