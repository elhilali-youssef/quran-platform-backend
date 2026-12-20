package com.example.quranplatform.session.dto;

import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.resource.dto.ResourceDto;

import java.time.Instant;
import java.util.List;

public record WorkspaceDto(SessionDto session, GroupContext group, ViewerContext viewer,
                           Permissions permissions, MeetingInfo meeting, List<QuranRefDto> quranReferences,
                           List<ResourceDto> resources, List<BoardSummaryDto> blackboards,
                           SummaryDto summary, AttendancePanel attendance, CorrectionsPanel corrections,
                           AssignmentsPanel assignments, VerseActivityPanel verseActivity, Instant generatedAt) {}
