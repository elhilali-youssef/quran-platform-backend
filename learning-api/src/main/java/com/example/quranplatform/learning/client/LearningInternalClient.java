package com.example.quranplatform.learning.client;

import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.common.api.ActorRef;
import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.resource.dto.ResourceDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** HTTP client for learning-service internal APIs (assignments, corrections, resources, blackboards). */
@Component
public class LearningInternalClient {
    private final InternalClient http;
    private final AppProperties properties;

    public LearningInternalClient(InternalClient http, AppProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    private String base() { return properties.getClients().getLearningUrl(); }

    public LearningDtos.AssignmentInternal findAssignment(UUID id) {
        try {
            return http.get(base(), "/internal/v1/assignments/" + id, LearningDtos.AssignmentInternal.class);
        } catch (com.example.quranplatform.common.error.ApiException e) {
            if (e.getStatus() == HttpStatus.NOT_FOUND) return null;
            throw e;
        }
    }

    public boolean hasCurrentSubmission(UUID assignmentId, UUID studentId) {
        Boolean b = http.get(base(), "/internal/v1/assignments/" + assignmentId + "/current-submission?studentId=" + studentId,
                Boolean.class);
        return Boolean.TRUE.equals(b);
    }

    public List<LearningDtos.AssignmentInternal> dueAssignments(Instant from, Instant to) {
        LearningDtos.AssignmentInternal[] arr = http.get(base(),
                "/internal/v1/assignments/due?from=" + from + "&to=" + to, LearningDtos.AssignmentInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<StudentAssignmentDto> listForMe(CurrentUser actor) {
        StudentAssignmentDto[] arr = http.post(base(), "/internal/v1/assignments/list-for-me", ActorRef.from(actor),
                StudentAssignmentDto[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<LearningDtos.PendingSubmissionInternal> pendingSubmissions(List<UUID> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        LearningDtos.PendingSubmissionInternal[] arr = http.post(base(),
                "/internal/v1/assignments/pending-submissions", groupIds, LearningDtos.PendingSubmissionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public int activeAssignmentCount(UUID groupId) {
        Number n = http.get(base(), "/internal/v1/assignments/active-count?groupId=" + groupId, Number.class);
        return n == null ? 0 : n.intValue();
    }

    public List<LearningDtos.CorrectionInternal> correctionsByStudent(UUID studentId) {
        LearningDtos.CorrectionInternal[] arr = http.get(base(),
                "/internal/v1/recitation/corrections/by-student/" + studentId, LearningDtos.CorrectionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<LearningDtos.CorrectionInternal> correctionsBySession(UUID sessionId) {
        LearningDtos.CorrectionInternal[] arr = http.get(base(),
                "/internal/v1/recitation/corrections/by-session/" + sessionId, LearningDtos.CorrectionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<LearningDtos.CorrectionInternal> correctionsByGroups(List<UUID> groupIds, List<String> statuses) {
        if (groupIds == null || groupIds.isEmpty()) return List.of();
        LearningDtos.CorrectionInternal[] arr = http.post(base(),
                "/internal/v1/recitation/corrections/by-groups",
                new LearningDtos.CorrectionsQuery(groupIds, statuses), LearningDtos.CorrectionInternal[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public LearningDtos.WorkspaceAssignmentsPanel workspacePanel(LearningDtos.WorkspaceAssignmentsQuery query) {
        return http.post(base(), "/internal/v1/assignments/workspace-panel", query,
                LearningDtos.WorkspaceAssignmentsPanel.class);
    }

    public List<ResourceDto> readableResourcesForGroup(CurrentUser actor, UUID groupId) {
        ResourceDto[] arr = http.post(base(), "/internal/v1/resources/readable-for-group",
                new LearningDtos.ResourceGroupQuery(ActorRef.from(actor), groupId), ResourceDto[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public List<BoardSummaryDto> blackboardSummariesForSession(CurrentUser actor, UUID sessionId) {
        BoardSummaryDto[] arr = http.post(base(), "/internal/v1/blackboards/summaries-for-session",
                new LearningDtos.BlackboardSessionQuery(ActorRef.from(actor), sessionId), BoardSummaryDto[].class);
        return arr == null ? List.of() : List.of(arr);
    }

    public LearningDtos.LearningStats stats() {
        return http.get(base(), "/internal/v1/learning/stats", LearningDtos.LearningStats.class);
    }
}
