package com.example.quranplatform.assignment.controller;

import com.example.quranplatform.assignment.dto.AssignmentDetailDto;
import com.example.quranplatform.assignment.dto.AssignmentDto;
import com.example.quranplatform.assignment.dto.CreateAssignmentRequest;
import com.example.quranplatform.assignment.dto.ReviewSubmissionRequest;
import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.assignment.dto.SubmissionDto;
import com.example.quranplatform.assignment.dto.SubmitRequest;
import com.example.quranplatform.assignment.service.AssignmentService;
import com.example.quranplatform.common.security.CurrentUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Assignments & submissions")
public class AssignmentController {
    private final AssignmentService service;
    private final CurrentUserService currentUserService;

    @PostMapping("/sessions/{sessionId}/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentDto create(@PathVariable UUID sessionId,
                                                  @Valid @RequestBody CreateAssignmentRequest request) {
        return service.create(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @GetMapping("/sessions/{sessionId}/assignments")
    public List<AssignmentDto> listForSession(@PathVariable UUID sessionId) {
        return service.listForSession(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/students/me/assignments")
    public List<StudentAssignmentDto> mine() {
        return service.listForMe(currentUserService.requireCurrentUser());
    }

    @GetMapping("/assignments/{assignmentId}")
    public AssignmentDetailDto get(@PathVariable UUID assignmentId) {
        return service.get(currentUserService.requireCurrentUser(), assignmentId);
    }

    @PostMapping("/assignments/{assignmentId}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public SubmissionDto submit(@PathVariable UUID assignmentId,
                                                  @Valid @RequestBody SubmitRequest request) {
        return service.submit(currentUserService.requireCurrentUser(), assignmentId, request);
    }

    @GetMapping("/assignments/{assignmentId}/submissions")
    public List<SubmissionDto> listSubmissions(@PathVariable UUID assignmentId) {
        return service.listSubmissions(currentUserService.requireCurrentUser(), assignmentId);
    }

    @GetMapping("/submissions/{submissionId}")
    public SubmissionDto getSubmission(@PathVariable UUID submissionId) {
        return service.getSubmission(currentUserService.requireCurrentUser(), submissionId);
    }

    @PostMapping("/submissions/{submissionId}/review")
    public SubmissionDto review(@PathVariable UUID submissionId,
                                                  @Valid @RequestBody ReviewSubmissionRequest request) {
        return service.review(currentUserService.requireCurrentUser(), submissionId, request);
    }
}
