package com.example.quranplatform.internal.controller;

import io.swagger.v3.oas.annotations.Hidden;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.assignment.entity.Assignment;
import com.example.quranplatform.assignment.entity.AssignmentStatus;
import com.example.quranplatform.assignment.entity.AssignmentSubmission;
import com.example.quranplatform.assignment.entity.AssignmentSubmissionStatus;
import com.example.quranplatform.assignment.repository.AssignmentRepository;
import com.example.quranplatform.assignment.repository.AssignmentSubmissionRepository;
import com.example.quranplatform.assignment.service.AssignmentService;
import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.blackboard.service.BlackboardService;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.api.ActorRef;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.course.repository.CourseRepository;
import com.example.quranplatform.learning.client.LearningDtos;
import com.example.quranplatform.recitation.entity.CorrectionStatus;
import com.example.quranplatform.recitation.entity.RecitationCorrection;
import com.example.quranplatform.recitation.repository.RecitationCorrectionRepository;
import com.example.quranplatform.resource.dto.ResourceDto;
import com.example.quranplatform.resource.entity.ResourceStatus;
import com.example.quranplatform.resource.repository.ResourceRepository;
import com.example.quranplatform.resource.service.ResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Service-to-service APIs owned by learning-service (assignments, corrections, resources, blackboards). */
@Hidden
@RestController
@RequestMapping("/internal/v1")
@RequiredArgsConstructor
public class LearningInternalController {
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final AssignmentService assignmentService;
    private final RecitationCorrectionRepository correctionRepository;
    private final ResourceService resourceService;
    private final ResourceRepository resourceRepository;
    private final CourseRepository courseRepository;
    private final BlackboardService blackboardService;
    private final ClassroomInternalClient classroom;
    private final AccessInternalClient access;

    @GetMapping("/assignments/{id}")
    public LearningDtos.AssignmentInternal assignment(@PathVariable UUID id) {
        Assignment a = assignmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Assignment"));
        return toInternal(a);
    }

    @GetMapping("/assignments/{id}/current-submission")
    public boolean hasCurrentSubmission(@PathVariable UUID id, @RequestParam UUID studentId) {
        return !submissionRepository.findByAssignmentIdAndStudentIdAndCurrentTrue(id, studentId).isEmpty();
    }

    @GetMapping("/assignments/due")
    public List<LearningDtos.AssignmentInternal> due(@RequestParam Instant from, @RequestParam Instant to) {
        return assignmentRepository.findByStatusAndDueAtBetweenOrderByDueAtAsc(AssignmentStatus.PUBLISHED, from, to)
                .stream().map(this::toInternal).toList();
    }

    @PostMapping("/assignments/list-for-me")
    public List<StudentAssignmentDto> listForMe(@RequestBody ActorRef actor) {
        return assignmentService.listForMe(actor.toCurrentUser());
    }

    @PostMapping("/assignments/pending-submissions")
    public List<LearningDtos.PendingSubmissionInternal> pendingSubmissions(@RequestBody List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        List<AssignmentSubmission> subs = submissionRepository.findCurrentByGroupIdsAndStatuses(groupIds,
                List.of(AssignmentSubmissionStatus.SUBMITTED, AssignmentSubmissionStatus.REVIEWING));
        Map<UUID, Assignment> assignments = new HashMap<>();
        for (Assignment a : assignmentRepository.findAllById(subs.stream().map(AssignmentSubmission::getAssignmentId).distinct().toList())) {
            assignments.put(a.getId(), a);
        }
        return subs.stream().map(s -> new LearningDtos.PendingSubmissionInternal(s.getId(), s.getAssignmentId(),
                        assignments.get(s.getAssignmentId()) == null ? null : assignments.get(s.getAssignmentId()).getTitle(),
                        s.getGroupId(), s.getStudentId(), s.getAttemptNumber(), s.getStatus().name(), s.isLate(), s.getSubmittedAt()))
                .toList();
    }

    @GetMapping("/assignments/active-count")
    public int activeCount(@RequestParam UUID groupId) {
        return (int) assignmentRepository.findByGroupIdIn(List.of(groupId)).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.PUBLISHED).count();
    }

    @PostMapping("/assignments/workspace-panel")
    public LearningDtos.WorkspaceAssignmentsPanel workspacePanel(@RequestBody LearningDtos.WorkspaceAssignmentsQuery query) {
        List<Assignment> assignments = assignmentRepository.findBySessionIdOrderByCreatedAtAsc(query.sessionId()).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.PUBLISHED).toList();
        Instant now = Instant.now();
        int pendingReview = 0;
        int viewerNeedsAction = 0;
        List<LearningDtos.WorkspaceAssignmentItem> items = new ArrayList<>();
        for (Assignment a : assignments) {
            String viewerStatus = null;
            Integer attempts = null;
            if (query.activeStudent() || query.wasStudent()) {
                List<AssignmentSubmission> mine = submissionRepository
                        .findByAssignmentIdAndStudentIdOrderByAttemptNumberDesc(a.getId(), query.viewerId());
                attempts = mine.size();
                viewerStatus = mine.stream().filter(AssignmentSubmission::isCurrent).findFirst()
                        .map(s -> s.getStatus().name()).orElse(null);
                if (viewerStatus == null || "CHANGES_REQUESTED".equals(viewerStatus)) {
                    boolean overdue = a.getDueAt() != null && now.isAfter(a.getDueAt());
                    if (!overdue || a.isAllowLateSubmissions()) viewerNeedsAction++;
                }
            }
            int assignmentPending = 0;
            if (query.teacherOrAdmin()) {
                for (AssignmentSubmission s : submissionRepository.findByAssignmentIdAndCurrentTrueOrderBySubmittedAtDesc(a.getId())) {
                    if (s.getStatus() == AssignmentSubmissionStatus.SUBMITTED
                            || s.getStatus() == AssignmentSubmissionStatus.REVIEWING) assignmentPending++;
                }
            }
            pendingReview += assignmentPending;
            items.add(new LearningDtos.WorkspaceAssignmentItem(a.getId(), a.getTitle(), a.getSubmissionType().name(),
                    a.getDueAt(), a.getDueAt() != null && now.isAfter(a.getDueAt()), viewerStatus, attempts, assignmentPending));
        }
        return new LearningDtos.WorkspaceAssignmentsPanel(assignments.size(), pendingReview, viewerNeedsAction, items);
    }

    @GetMapping("/recitation/corrections/by-student/{studentId}")
    public List<LearningDtos.CorrectionInternal> correctionsByStudent(@PathVariable UUID studentId) {
        return correctionRepository.findByStudentIdOrderByCreatedAtDesc(studentId).stream().map(this::toInternal).toList();
    }

    @GetMapping("/recitation/corrections/by-session/{sessionId}")
    public List<LearningDtos.CorrectionInternal> correctionsBySession(@PathVariable UUID sessionId) {
        return correctionRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream().map(this::toInternal).toList();
    }

    @PostMapping("/recitation/corrections/by-groups")
    public List<LearningDtos.CorrectionInternal> correctionsByGroups(@RequestBody LearningDtos.CorrectionsQuery query) {
        if (query == null || query.groupIds() == null || query.groupIds().isEmpty()) return List.of();
        List<RecitationCorrection> rows;
        if (query.statuses() == null || query.statuses().isEmpty()) {
            rows = correctionRepository.findByGroupIdInOrderByCreatedAtDesc(query.groupIds());
        } else {
            List<CorrectionStatus> statuses = query.statuses().stream().map(CorrectionStatus::valueOf).toList();
            rows = correctionRepository.findByGroupIdInAndStatusInOrderByCreatedAtDesc(query.groupIds(), statuses);
        }
        return rows.stream().map(this::toInternal).toList();
    }

    @PostMapping("/resources/readable-for-group")
    public List<ResourceDto> readableResources(@RequestBody LearningDtos.ResourceGroupQuery query) {
        return resourceService.listReadableForGroup(query.actor().toCurrentUser(), query.groupId());
    }

    @PostMapping("/blackboards/summaries-for-session")
    public List<BoardSummaryDto> blackboardsForSession(@RequestBody LearningDtos.BlackboardSessionQuery query) {
        return blackboardService.listForSession(query.actor().toCurrentUser(), query.sessionId());
    }

    @GetMapping("/learning/stats")
    public LearningDtos.LearningStats stats() {
        return new LearningDtos.LearningStats(resourceRepository.countByStatus(ResourceStatus.AVAILABLE), courseRepository.count());
    }

    private LearningDtos.AssignmentInternal toInternal(Assignment a) {
        return new LearningDtos.AssignmentInternal(a.getId(), a.getGroupId(), a.getSessionId(), a.getTitle(),
                a.getSubmissionType().name(), a.getStatus().name(), a.getDueAt(), a.isAllowLateSubmissions(),
                a.getMaxAttempts(), a.getCourseLessonId(), a.getTajweedRuleId(), a.getEditionId(), a.getSurahNumber(),
                a.getAyahNumber(), a.getCreatedAt(), a.getUpdatedAt());
    }

    private LearningDtos.CorrectionInternal toInternal(RecitationCorrection c) {
        return new LearningDtos.CorrectionInternal(c.getId(), c.getSessionId(), c.getGroupId(), c.getStudentId(),
                c.getAyahId(), c.getEditionId(), c.getSurahNumber(), c.getAyahNumber(), c.getTajweedRuleId(),
                c.getStatus().name(), c.getObservation(), c.getCreatedAt(), c.getPublishedAt(), c.getResolvedAt(),
                c.getLastPracticeAt());
    }
}
