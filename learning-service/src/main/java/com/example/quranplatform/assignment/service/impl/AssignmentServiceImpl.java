package com.example.quranplatform.assignment.service.impl;

import com.example.quranplatform.assignment.dto.AssignmentDetailDto;
import com.example.quranplatform.assignment.dto.AssignmentDto;
import com.example.quranplatform.assignment.dto.CreateAssignmentRequest;
import com.example.quranplatform.assignment.dto.ReviewDto;
import com.example.quranplatform.assignment.dto.ReviewSubmissionRequest;
import com.example.quranplatform.assignment.dto.StudentAssignmentDto;
import com.example.quranplatform.assignment.dto.SubmissionDto;
import com.example.quranplatform.assignment.dto.SubmitRequest;
import com.example.quranplatform.assignment.entity.Assignment;
import com.example.quranplatform.assignment.entity.AssignmentStatus;
import com.example.quranplatform.assignment.entity.AssignmentSubmission;
import com.example.quranplatform.assignment.entity.AssignmentSubmissionReview;
import com.example.quranplatform.assignment.entity.AssignmentSubmissionStatus;
import com.example.quranplatform.assignment.entity.AssignmentSubmissionType;
import com.example.quranplatform.assignment.repository.AssignmentRepository;
import com.example.quranplatform.assignment.repository.AssignmentSubmissionRepository;
import com.example.quranplatform.assignment.repository.AssignmentSubmissionReviewRepository;
import com.example.quranplatform.assignment.service.AssignmentService;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.recitation.entity.RecitationSubmission;
import com.example.quranplatform.recitation.entity.RecitationSubmissionReview;
import com.example.quranplatform.recitation.entity.TajweedRule;
import com.example.quranplatform.recitation.repository.RecitationSubmissionRepository;
import com.example.quranplatform.recitation.repository.RecitationSubmissionReviewRepository;
import com.example.quranplatform.recitation.repository.TajweedRuleRepository;
import com.example.quranplatform.resource.entity.Resource;
import com.example.quranplatform.resource.entity.ResourceAttachment;
import com.example.quranplatform.resource.entity.ResourcePurpose;
import com.example.quranplatform.resource.repository.ResourceAttachmentRepository;
import com.example.quranplatform.resource.service.ResourceService;
import com.example.quranplatform.session.entity.SessionStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AssignmentServiceImpl implements AssignmentService {
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final AssignmentSubmissionReviewRepository reviewRepository;
    private final ClassroomInternalClient sessionService;
    private final AccessInternalClient groupAccess;
    private final QuranInternalClient quranService;
    private final TajweedRuleRepository tajweedRuleRepository;
    private final CourseLessonRepository lessonRepository;
    private final ResourceService resourceService;
    private final ResourceAttachmentRepository attachmentRepository;
    private final RecitationSubmissionRepository recitationSubmissionRepository;
    private final RecitationSubmissionReviewRepository recitationReviewRepository;
    private final OutboxService outboxService;
    private final AuditService auditService;
    private final AppProperties properties;

    // ---- Create ----
    @Transactional
    public AssignmentDto create(CurrentUser actor, UUID sessionId, CreateAssignmentRequest req) {
        var session = sessionService.requireSession(sessionId);
        groupAccess.requireCanTeachGroup(actor, session.groupId());
        if (SessionStatus.CANCELLED.name().equals(session.status())) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Assignments cannot be created for a cancelled session.");
        }
        if (req.courseLessonId() != null && !lessonRepository.existsById(req.courseLessonId())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "courseLessonId does not reference an existing lesson.");
        }
        if (req.tajweedRuleId() != null) {
            TajweedRule rule = tajweedRuleRepository.findById(req.tajweedRuleId()).orElseThrow(() ->
                    ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "tajweedRuleId does not reference an existing rule."));
            if (!rule.isActive()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "The selected Tajweed rule is inactive.");
        }
        AyahInfo ayah = null;
        if (req.editionId() != null || req.surahNumber() != null || req.ayahNumber() != null) {
            if (req.editionId() == null || req.surahNumber() == null || req.ayahNumber() == null) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide editionId, surahNumber and ayahNumber together for a Quran reference.");
            }
            try { ayah = quranService.requireAyah(req.editionId(), req.surahNumber(), req.ayahNumber()); }
            catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Quran reference does not resolve in the selected edition."); }
            if ((req.rangeEndSurahNumber() == null) != (req.rangeEndAyahNumber() == null)) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide both rangeEndSurahNumber and rangeEndAyahNumber.");
            }
            if (req.rangeEndSurahNumber() != null) {
                AyahInfo end;
                try { end = quranService.requireAyah(req.editionId(), req.rangeEndSurahNumber(), req.rangeEndAyahNumber()); }
                catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Quran range end does not resolve in the selected edition."); }
                if (end.surahNumber() < ayah.surahNumber() || (end.surahNumber() == ayah.surahNumber() && end.ayahNumber() < ayah.ayahNumber())) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Quran range end must not be before the start.");
                }
            }
        } else if (req.rangeEndSurahNumber() != null || req.rangeEndAyahNumber() != null) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A range end requires a starting Quran reference.");
        }
        Assignment a = new Assignment();
        a.setGroupId(session.groupId());
        a.setSessionId(sessionId);
        a.setCourseLessonId(req.courseLessonId());
        a.setTajweedRuleId(req.tajweedRuleId());
        if (ayah != null) {
            a.setEditionId(ayah.editionId());
            a.setSurahNumber(ayah.surahNumber());
            a.setAyahNumber(ayah.ayahNumber());
            a.setRangeEndSurahNumber(req.rangeEndSurahNumber());
            a.setRangeEndAyahNumber(req.rangeEndAyahNumber());
        }
        a.setTitle(req.title().trim());
        a.setInstructions(req.instructions().trim());
        a.setSubmissionType(req.submissionType());
        a.setDueAt(req.dueAt());
        a.setAllowLateSubmissions(req.allowLateSubmissions() == null || req.allowLateSubmissions());
        a.setStatus(AssignmentStatus.PUBLISHED);
        a.setCreatedBy(actor.id());
        a.setMaxAttempts(req.maxAttempts() == null ? 5 : req.maxAttempts());
        a = assignmentRepository.save(a);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("assignmentId", a.getId().toString());
        payload.put("groupId", a.getGroupId().toString());
        payload.put("sessionId", sessionId.toString());
        payload.put("title", a.getTitle());
        payload.put("submissionType", a.getSubmissionType().name());
        payload.put("dueAt", a.getDueAt() == null ? "" : a.getDueAt().toString());
        outboxService.record("ASSIGNMENT", a.getId().toString(), DomainEventType.ASSIGNMENT_CREATED.name(), payload,
                "assignment-created:" + a.getId());
        auditService.record(actor.id(), actor.keycloakSubject(), "ASSIGNMENT_CREATED", "ASSIGNMENT", a.getId().toString(), null,
                Map.of("groupId", a.getGroupId().toString(), "sessionId", sessionId.toString(), "type", a.getSubmissionType().name()), null);
        return toDto(a);
    }

    // ---- Read ----
    @Transactional(readOnly = true)
    public List<AssignmentDto> listForSession(CurrentUser actor, UUID sessionId) {
        var session = sessionService.requireVisibleSession(actor, sessionId);
        boolean teaching = actor.platformAdmin() || groupAccess.canTeachGroup(actor, session.groupId());
        boolean participant = groupAccess.wasStudentInGroup(actor.id(), session.groupId(), session.scheduledLocalDate());
        if (!teaching && !participant) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this session's assignments.");
        }
        return assignmentRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<StudentAssignmentDto> listForMe(CurrentUser actor) {
        List<UUID> groupIds = groupAccess.accessibleGroupIds(actor, LocalDate.now());
        if (groupIds.isEmpty()) return List.of();
        List<Assignment> assignments = assignmentRepository.findByGroupIdInAndStatusOrderByDueAtAscCreatedAtDesc(groupIds, AssignmentStatus.PUBLISHED);
        Instant now = Instant.now();
        List<StudentAssignmentDto> result = new ArrayList<>();
        for (Assignment a : assignments) {
            if (!groupAccess.wasStudentInGroup(actor.id(), a.getGroupId(), LocalDate.now())) continue;
            List<AssignmentSubmission> attempts = submissionRepository.findByAssignmentIdAndStudentIdOrderByAttemptNumberDesc(a.getId(), actor.id());
            AssignmentSubmission current = attempts.stream().filter(AssignmentSubmission::isCurrent).findFirst().orElse(attempts.isEmpty() ? null : attempts.get(0));
            boolean open = (a.getDueAt() == null || now.isBefore(a.getDueAt()) || a.isAllowLateSubmissions()) && attempts.size() < a.getMaxAttempts();
            boolean overdue = a.getDueAt() != null && now.isAfter(a.getDueAt());
            result.add(new StudentAssignmentDto(toDto(a), current == null ? null : toSubmissionDto(current, true), attempts.size(), a.getMaxAttempts(), open, overdue));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public AssignmentDetailDto get(CurrentUser actor, UUID assignmentId) {
        Assignment a = require(assignmentId);
        boolean teaching = canReview(actor, a);
        boolean coordinator = actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, a.getGroupId());
        boolean student = isStudentInAssignment(a, actor.id());
        if (!(teaching || coordinator || student)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this assignment.");
        }
        List<SubmissionDto> submissions;
        SubmissionDto current = null;
        if (teaching || coordinator) {
            submissions = submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId).stream().map(s -> toSubmissionDto(s, true)).toList();
            if (student) {
                List<AssignmentSubmission> own = submissionRepository.findByAssignmentIdAndStudentIdOrderByAttemptNumberDesc(assignmentId, actor.id());
                current = own.stream().filter(AssignmentSubmission::isCurrent).findFirst().map(s -> toSubmissionDto(s, true)).orElse(null);
            }
        } else {
            List<AssignmentSubmission> own = submissionRepository.findByAssignmentIdAndStudentIdOrderByAttemptNumberDesc(assignmentId, actor.id());
            submissions = own.stream().map(s -> toSubmissionDto(s, true)).toList();
            current = own.stream().filter(AssignmentSubmission::isCurrent).findFirst().map(s -> toSubmissionDto(s, true)).orElse(null);
        }
        boolean canSubmit = student && (a.getDueAt() == null || Instant.now().isBefore(a.getDueAt()) || a.isAllowLateSubmissions());
        return new AssignmentDetailDto(toDto(a), teaching, canSubmit, a.getMaxAttempts(), current, submissions);
    }

    @Transactional(readOnly = true)
    public List<SubmissionDto> listSubmissions(CurrentUser actor, UUID assignmentId) {
        Assignment a = require(assignmentId);
        if (!(canReview(actor, a) || actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, a.getGroupId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only teachers or coordinators can list assignment submissions.");
        }
        return submissionRepository.findByAssignmentIdOrderBySubmittedAtDesc(assignmentId).stream().map(s -> toSubmissionDto(s, true)).toList();
    }

    @Transactional(readOnly = true)
    public SubmissionDto getSubmission(CurrentUser actor, UUID submissionId) {
        AssignmentSubmission s = submissionRepository.findById(submissionId).orElseThrow(() -> ApiException.notFound("Submission"));
        Assignment a = require(s.getAssignmentId());
        if (!s.getStudentId().equals(actor.id()) && !(canReview(actor, a) || actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, a.getGroupId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this submission.");
        }
        return toSubmissionDto(s, true);
    }

    // ---- Submit ----
    @Transactional
    public SubmissionDto submit(CurrentUser actor, UUID assignmentId, SubmitRequest req) {
        Assignment a = require(assignmentId);
        if (a.getStatus() != AssignmentStatus.PUBLISHED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This assignment is archived.");
        if (!isStudentInAssignment(a, actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only students in the assignment's group can submit it.");
        }
        if (a.getSubmissionType() == AssignmentSubmissionType.AUDIO && !properties.getPolicy().isStudentAudioSubmissionsEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FEATURE_DISABLED, "Audio submissions are disabled by platform policy.");
        }
        Instant now = Instant.now();
        boolean late = a.getDueAt() != null && now.isAfter(a.getDueAt());
        if (late && !a.isAllowLateSubmissions()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The due date has passed and late submissions are not allowed.");
        }
        long attempts = submissionRepository.countByAssignmentIdAndStudentId(assignmentId, actor.id());
        if (attempts >= a.getMaxAttempts()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The maximum number of submission attempts has been reached.");
        }
        AssignmentSubmission sub = new AssignmentSubmission();
        sub.setAssignmentId(assignmentId);
        sub.setGroupId(a.getGroupId());
        sub.setStudentId(actor.id());
        sub.setAttemptNumber((int) attempts + 1);
        sub.setCurrent(true);
        sub.setStatus(AssignmentSubmissionStatus.SUBMITTED);
        sub.setLate(late);
        sub.setSubmittedAt(now);
        List<UUID> attachedResources = new ArrayList<>();
        UUID audioResourceId = null;
        Integer durationSeconds = null;
        boolean consent = false;
        switch (a.getSubmissionType()) {
            case TEXT -> {
                if (req.textContent() == null || req.textContent().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "textContent is required for a TEXT assignment.");
                sub.setTextContent(req.textContent().trim());
            }
            case FILE -> {
                if (req.resourceId() == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "resourceId is required for a FILE assignment.");
                Resource r = resourceService.requireAvailableOwned(actor, req.resourceId());
                if (r.getContentType().startsWith("audio/")) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Use an AUDIO assignment for audio resources.");
                sub.setResourceId(r.getId());
                attachedResources.add(r.getId());
            }
            case AUDIO -> {
                if (req.audioResourceId() == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "audioResourceId is required for an AUDIO assignment.");
                if (!Boolean.TRUE.equals(req.consentConfirmed())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Explicit consent confirmation is required for audio submissions.");
                Resource r = resourceService.requireAvailableOwned(actor, req.audioResourceId());
                if (!r.getContentType().startsWith("audio/")) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "audioResourceId must reference an audio resource.");
                if (r.getPurpose() != com.example.quranplatform.resource.entity.ResourcePurpose.RECITATION_AUDIO && r.getPurpose() != com.example.quranplatform.resource.entity.ResourcePurpose.STUDENT_SUBMISSION && r.getPurpose() != com.example.quranplatform.resource.entity.ResourcePurpose.GENERAL) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "The resource purpose is not suitable for a recitation audio submission.");
                }
                if (req.durationSeconds() != null && (req.durationSeconds() < 0 || req.durationSeconds() > 7200)) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "durationSeconds is out of range.");
                }
                audioResourceId = r.getId();
                durationSeconds = req.durationSeconds();
                consent = true;
                sub.setAudioResourceId(audioResourceId);
                attachedResources.add(audioResourceId);
            }
            case ACKNOWLEDGEMENT -> {
                if (!Boolean.TRUE.equals(req.acknowledged())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "acknowledged must be true for an ACKNOWLEDGEMENT assignment.");
                sub.setAcknowledgementNote(req.acknowledgementNote() == null ? null : req.acknowledgementNote().trim());
            }
        }
        // Supersede previous current attempt; attempts are preserved.
        for (AssignmentSubmission prev : submissionRepository.findByAssignmentIdAndStudentIdAndCurrentTrue(assignmentId, actor.id())) {
            prev.setCurrent(false);
            submissionRepository.save(prev);
        }
        sub = submissionRepository.save(sub);
        for (UUID resourceId : attachedResources) {
            ResourceAttachment att = new ResourceAttachment();
            att.setResourceId(resourceId);
            att.setTargetType("ASSIGNMENT_SUBMISSION");
            att.setTargetId(sub.getId());
            att.setAttachedBy(actor.id());
            attachmentRepository.save(att);
        }
        if (a.getSubmissionType() == AssignmentSubmissionType.AUDIO) {
            RecitationSubmission rs = new RecitationSubmission();
            rs.setAssignmentId(assignmentId);
            rs.setSubmissionId(sub.getId());
            rs.setStudentId(actor.id());
            rs.setGroupId(a.getGroupId());
            rs.setResourceId(audioResourceId);
            rs.setConsentConfirmed(consent);
            rs.setDurationSeconds(durationSeconds);
            rs.setCurrent(true);
            rs.setStatus("SUBMITTED");
            rs = recitationSubmissionRepository.save(rs);
            sub.setRecitationSubmissionId(rs.getId());
            sub = submissionRepository.save(sub);
        }
        auditService.record(actor.id(), actor.keycloakSubject(), "ASSIGNMENT_SUBMITTED", "ASSIGNMENT_SUBMISSION", sub.getId().toString(), null,
                Map.of("assignmentId", assignmentId.toString(), "attemptNumber", sub.getAttemptNumber(), "late", late), null);
        return toSubmissionDto(sub, true);
    }

    // ---- Review ----
    @Transactional
    public SubmissionDto review(CurrentUser actor, UUID submissionId, ReviewSubmissionRequest req) {
        AssignmentSubmission sub = submissionRepository.findById(submissionId).orElseThrow(() -> ApiException.notFound("Submission"));
        Assignment a = require(sub.getAssignmentId());
        if (!canReview(actor, a)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the assignment's teacher can review submissions.");
        }
        if (!sub.isCurrent()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only the current submission can be reviewed. Older attempts are preserved as history.");
        }
        if (req.decision() == AssignmentSubmissionStatus.SUBMITTED) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "decision must be REVIEWING, CHANGES_REQUESTED or REVIEWED.");
        AssignmentSubmissionReview review = new AssignmentSubmissionReview();
        review.setSubmissionId(submissionId);
        review.setReviewerId(actor.id());
        review.setDecision(req.decision());
        review.setFeedback(req.feedback() == null ? null : req.feedback().trim());
        review.setScore(req.score());
        review = reviewRepository.save(review);
        sub.setStatus(req.decision());
        sub.setLastReviewedAt(Instant.now());
        sub.setLastReviewedBy(actor.id());
        if (req.feedback() != null) sub.setLastFeedback(req.feedback().trim());
        if (req.score() != null) sub.setScore(req.score());
        sub = submissionRepository.save(sub);
        if (a.getSubmissionType() == AssignmentSubmissionType.AUDIO && sub.getRecitationSubmissionId() != null) {
            RecitationSubmission rs = recitationSubmissionRepository.findById(sub.getRecitationSubmissionId()).orElse(null);
            if (rs != null) {
                String rsStatus = switch (req.decision()) {
                    case REVIEWING -> "REVIEWING";
                    case CHANGES_REQUESTED -> "CHANGES_REQUESTED";
                    case REVIEWED -> "REVIEWED";
                    default -> rs.getStatus();
                };
                rs.setStatus(rsStatus);
                rs.setReviewedBy(actor.id());
                rs.setReviewedAt(Instant.now());
                rs.setFeedback(req.feedback());
                recitationSubmissionRepository.save(rs);
                RecitationSubmissionReview rreview = new RecitationSubmissionReview();
                rreview.setRecitationSubmissionId(rs.getId());
                rreview.setReviewerId(actor.id());
                rreview.setStatus(rsStatus);
                rreview.setFeedback(req.feedback());
                recitationReviewRepository.save(rreview);
            }
        }
        auditService.record(actor.id(), actor.keycloakSubject(), "SUBMISSION_REVIEWED", "ASSIGNMENT_SUBMISSION", submissionId.toString(),
                null, Map.of("studentId", sub.getStudentId().toString(), "decision", req.decision().name(),
                        "score", req.score() == null ? "" : req.score().toString()), req.feedback());
        return toSubmissionDto(sub, true);
    }

    // ---- Helpers ----
    private boolean canReview(CurrentUser actor, Assignment a) {
        return actor.platformAdmin() || groupAccess.canTeachGroup(actor, a.getGroupId());
    }
    private boolean isStudentInAssignment(Assignment a, UUID userId) {
        LocalDate today = LocalDate.now();
        if (groupAccess.isActiveStudentInGroup(userId, a.getGroupId(), today)) return true;
        if (a.getSessionId() != null) {
            var s = sessionService.requireSession(a.getSessionId());
            return groupAccess.wasStudentInGroup(userId, a.getGroupId(), s.scheduledLocalDate());
        }
        return false;
    }
    private Assignment require(UUID id) { return assignmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Assignment")); }

    private AssignmentDto toDto(Assignment a) {
        return new AssignmentDto(a.getId(), a.getGroupId(), a.getSessionId(), a.getCourseLessonId(), a.getTajweedRuleId(), a.getEditionId(),
                a.getSurahNumber(), a.getAyahNumber(), a.getRangeEndSurahNumber(), a.getRangeEndAyahNumber(), a.getTitle(), a.getInstructions(),
                a.getSubmissionType().name(), a.getDueAt(), a.isAllowLateSubmissions(), a.getStatus().name(), a.getCreatedBy(), a.getMaxAttempts(),
                a.getCreatedAt(), a.getUpdatedAt());
    }
    private SubmissionDto toSubmissionDto(AssignmentSubmission s, boolean includeReviews) {
        List<ReviewDto> reviews = includeReviews ? reviewRepository.findBySubmissionIdOrderByCreatedAtAsc(s.getId()).stream()
                .map(r -> new ReviewDto(r.getId(), r.getReviewerId(), r.getDecision().name(), r.getFeedback(), r.getScore(), r.getCreatedAt())).toList() : List.of();
        String recitationStatus = null;
        boolean consent = false;
        Integer duration = null;
        if (s.getRecitationSubmissionId() != null) {
            RecitationSubmission rs = recitationSubmissionRepository.findById(s.getRecitationSubmissionId()).orElse(null);
            if (rs != null) {
                recitationStatus = rs.getStatus();
                consent = rs.isConsentConfirmed();
                duration = rs.getDurationSeconds();
            }
        }
        return new SubmissionDto(s.getId(), s.getAssignmentId(), s.getGroupId(), s.getStudentId(), s.getAttemptNumber(), s.isCurrent(),
                s.getStatus().name(), s.getTextContent(), s.getResourceId(), s.getAudioResourceId(), s.getRecitationSubmissionId(),
                recitationStatus, consent, duration, s.getAcknowledgementNote(), s.isLate(), s.getSubmittedAt(), s.getLastReviewedAt(),
                s.getLastReviewedBy(), s.getScore(), s.getLastFeedback(), reviews);
    }
}
