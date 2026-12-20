package com.example.quranplatform.group.service;

import com.example.quranplatform.common.api.PageResponse;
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
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.identity.dto.UserSummary;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface GroupService {
    PageResponse<GroupDto> list(CurrentUser actor, GroupStatus status, Pageable pageable);
    GroupDto get(CurrentUser actor, UUID groupId);
    GroupDto create(CurrentUser actor, CreateGroupRequest req);
    GroupDto update(CurrentUser actor, UUID groupId, UpdateGroupRequest req);
    GroupDto archive(CurrentUser actor, UUID groupId);
    GroupDto reactivate(CurrentUser actor, UUID groupId);
    List<MemberDto> members(CurrentUser actor, UUID groupId, boolean includeHistory);
    List<UserSummary> memberCandidates(CurrentUser actor, UUID groupId, String query);
    MemberDto addMember(CurrentUser actor, UUID groupId, AddMemberRequest req);
    MemberDto updateMembership(CurrentUser actor, UUID groupId, UUID membershipId, UpdateMembershipRequest req);
    MemberDto endMembership(CurrentUser actor, UUID groupId, UUID membershipId, LocalDate endDate);
    MemberDto transferStudent(CurrentUser actor, UUID sourceGroupId, UUID membershipId, TransferRequest req);
    List<SubstituteDto> substitutes(CurrentUser actor, UUID groupId);
    SubstituteDto addSubstitute(CurrentUser actor, UUID groupId, AddSubstituteRequest req);
    void removeSubstitute(CurrentUser actor, UUID groupId, UUID substituteId);
    GroupInfo findInfo(UUID groupId);
    Group requireActiveGroup(UUID groupId);
}
