package com.example.quranplatform.assignment.service;

import com.example.quranplatform.assignment.dto.AssignmentDetailDto;
import com.example.quranplatform.assignment.dto.AssignmentDto;
import com.example.quranplatform.assignment.dto.CreateAssignmentRequest;
import com.example.quranplatform.assignment.dto.ReviewSubmissionRequest;
import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.assignment.dto.SubmissionDto;
import com.example.quranplatform.assignment.dto.SubmitRequest;
import com.example.quranplatform.common.security.CurrentUser;

import java.util.List;
import java.util.UUID;

public interface AssignmentService {
    AssignmentDto create(CurrentUser actor, UUID sessionId, CreateAssignmentRequest req);
    List<AssignmentDto> listForSession(CurrentUser actor, UUID sessionId);
    List<StudentAssignmentDto> listForMe(CurrentUser actor);
    AssignmentDetailDto get(CurrentUser actor, UUID assignmentId);
    List<SubmissionDto> listSubmissions(CurrentUser actor, UUID assignmentId);
    SubmissionDto getSubmission(CurrentUser actor, UUID submissionId);
    SubmissionDto submit(CurrentUser actor, UUID assignmentId, SubmitRequest req);
    SubmissionDto review(CurrentUser actor, UUID submissionId, ReviewSubmissionRequest req);
}
