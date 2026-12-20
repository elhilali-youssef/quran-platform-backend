package com.example.quranplatform.verse.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.service.SessionService;
import com.example.quranplatform.verse.dto.CreateVerseActivityRequest;
import com.example.quranplatform.verse.dto.PresentVerseActivityRequest;
import com.example.quranplatform.verse.dto.ReviewVerseActivityRequest;
import com.example.quranplatform.verse.dto.UpdateVerseActivityRequest;
import com.example.quranplatform.verse.dto.VerseActivityDto;
import com.example.quranplatform.verse.dto.VerseActivityHistoryDto;
import com.example.quranplatform.verse.dto.VerseDefinition;
import com.example.quranplatform.verse.dto.VerseSection;
import com.example.quranplatform.verse.entity.VerseActivity;
import com.example.quranplatform.verse.entity.VerseActivityStatus;
import com.example.quranplatform.verse.entity.VerseActivityType;
import com.example.quranplatform.verse.entity.VerseActivityStatusHistory;
import com.example.quranplatform.verse.mapper.VerseActivityMapper;
import com.example.quranplatform.verse.repository.VerseActivityRepository;
import com.example.quranplatform.verse.repository.VerseActivityStatusHistoryRepository;
import com.example.quranplatform.verse.service.VerseActivityService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VerseActivityServiceImpl implements VerseActivityService {
    private final VerseActivityRepository activityRepository;
    private final VerseActivityStatusHistoryRepository historyRepository;
    private final SessionService sessionService;
    private final QuranInternalClient quranService;
    private final AccessInternalClient groupAccess;
    private final AppProperties properties;
    private final AuditService auditService;
    private final VerseActivityMapper verseActivityMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public VerseActivityDto create(CurrentUser actor, UUID sessionId, CreateVerseActivityRequest req) {
        Session session = sessionService.requireSession(sessionId);
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Verse activities are not available for a cancelled session.");
        }
        if (!session.isVerseActivityEnabled()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Verse activity is not enabled for this session.");
        }
        if (!groupAccess.isActiveStudentInGroup(actor.id(), session.getGroupId(), session.scheduledLocalDate())
                && !groupAccess.isActiveStudentInGroup(actor.id(), session.getGroupId(), java.time.LocalDate.now())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only students in this session's group can submit a verse activity.");
        }
        if (session.getVerseActivityDeadline() != null && Instant.now().isAfter(session.getVerseActivityDeadline())) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The verse activity deadline has passed.");
        }
        if (req.speechText() == null && req.reflectionText() == null) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "speechText or reflectionText is required.");
        }
        if (req.speechText() != null && req.speechText().isBlank() && req.reflectionText() == null) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "speechText must not be blank.");
        }
        if (activityRepository.findBySessionIdAndStudentId(sessionId, actor.id()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT, "Only one active verse activity submission is allowed per student and session. Update the existing submission instead.");
        }
        AyahInfo ayah = resolveAyah(req.ayahId(), req.editionId(), req.surahNumber(), req.ayahNumber());
        VerseActivity a = new VerseActivity();
        a.setSessionId(sessionId);
        a.setGroupId(session.getGroupId());
        a.setStudentId(actor.id());
        a.setEditionId(ayah.editionId());
        a.setAyahId(ayah.id());
        a.setSurahNumber(ayah.surahNumber());
        a.setAyahNumber(ayah.ayahNumber());
        a.setActivityType(parseType(req.activityType()));
        List<VerseDefinition> definitions = normalizeDefinitions(req.definitions());
        List<VerseSection> sections = normalizeSections(req.sections());
        if (!definitions.isEmpty()) a.setDefinitionsJson(writeJson(definitions));
        if (!sections.isEmpty()) a.setSectionsJson(writeJson(sections));
        a.setSpeechText(req.speechText() == null ? null : req.speechText().trim());
        a.setReflectionText(req.reflectionText() == null ? null : req.reflectionText().trim());
        a.setStatus(VerseActivityStatus.SUBMITTED);
        a.setSubmittedAt(Instant.now());
        a = activityRepository.save(a);
        history(a.getId(), null, VerseActivityStatus.SUBMITTED, actor.id(), "Submitted");
        auditService.record(actor.id(), actor.keycloakSubject(), "VERSE_ACTIVITY_SUBMITTED", "VERSE_ACTIVITY", a.getId().toString(), null,
                Map.of("sessionId", sessionId.toString(), "surahNumber", a.getSurahNumber(), "ayahNumber", a.getAyahNumber()), null);
        return toDto(a);
    }

    @Transactional
    public VerseActivityDto update(CurrentUser actor, UUID activityId, UpdateVerseActivityRequest req) {
        VerseActivity a = require(activityId);
        Session session = sessionService.requireSession(a.getSessionId());
        if (!a.getStudentId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the submitting student can edit this verse activity.");
        }
        if (a.getStatus() == VerseActivityStatus.PRESENTED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Presented verse activities cannot be edited.");
        }
        if (session.getVerseActivityDeadline() != null && Instant.now().isAfter(session.getVerseActivityDeadline())) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The verse activity deadline has passed.");
        }
        if (req.ayahId() != null && !req.ayahId().equals(a.getAyahId())) {
            AyahInfo ayah;
            try { ayah = quranService.requireAyahById(req.ayahId()); }
            catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId does not reference an existing Quran ayah."); }
            if (!ayah.editionId().equals(a.getEditionId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId must belong to the same edition.");
            a.setAyahId(ayah.id());
            a.setSurahNumber(ayah.surahNumber());
            a.setAyahNumber(ayah.ayahNumber());
        }
        if (req.speechText() != null) a.setSpeechText(req.speechText().isBlank() ? null : req.speechText().trim());
        if (req.reflectionText() != null) a.setReflectionText(req.reflectionText().isBlank() ? null : req.reflectionText().trim());
        if (req.activityType() != null) a.setActivityType(parseType(req.activityType()));
        if (req.definitions() != null) {
            List<VerseDefinition> definitions = normalizeDefinitions(req.definitions());
            a.setDefinitionsJson(definitions.isEmpty() ? null : writeJson(definitions));
        }
        if (req.sections() != null) {
            List<VerseSection> sections = normalizeSections(req.sections());
            a.setSectionsJson(sections.isEmpty() ? null : writeJson(sections));
        }
        if (a.getSpeechText() == null && a.getReflectionText() == null) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "speechText or reflectionText is required.");
        }
        a = activityRepository.save(a);
        auditService.record(actor.id(), actor.keycloakSubject(), "VERSE_ACTIVITY_UPDATED", "VERSE_ACTIVITY", activityId.toString(), null, null, null);
        return toDto(a);
    }

    @Transactional(readOnly = true)
    public List<VerseActivityDto> listForSession(CurrentUser actor, UUID sessionId) {
        Session session = sessionService.requireVisibleSession(actor, sessionId);
        boolean teaching = actor.platformAdmin() || groupAccess.canTeachGroup(actor, session.getGroupId())
                || (properties.getPolicy().isResponsibleCanReviewVerseActivity() && groupAccess.canCoordinateGroup(actor, session.getGroupId()));
        if (teaching) {
            return activityRepository.findBySessionIdOrderByPresentedOrderAscCreatedAtAsc(sessionId).stream().map(this::toDto).toList();
        }
        return activityRepository.findBySessionIdOrderByPresentedOrderAscCreatedAtAsc(sessionId).stream()
                .filter(a -> a.getStudentId().equals(actor.id())).map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<VerseActivityDto> listMine(CurrentUser actor) {
        return activityRepository.findByStudentIdOrderByCreatedAtDesc(actor.id()).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public VerseActivityDto get(CurrentUser actor, UUID activityId) {
        VerseActivity a = require(activityId);
        sessionService.requireVisibleSession(actor, a.getSessionId());
        boolean teaching = actor.platformAdmin() || groupAccess.canTeachGroup(actor, a.getGroupId())
                || (properties.getPolicy().isResponsibleCanReviewVerseActivity() && groupAccess.canCoordinateGroup(actor, a.getGroupId()));
        if (!teaching && !a.getStudentId().equals(actor.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this verse activity.");
        }
        return toDto(a);
    }

    @Transactional
    public VerseActivityDto review(CurrentUser actor, UUID activityId, ReviewVerseActivityRequest req) {
        VerseActivity a = require(activityId);
        requireReviewer(actor, a);
        if (a.getStatus() == VerseActivityStatus.PRESENTED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Presented verse activities cannot be reviewed again.");
        }
        VerseActivityStatus previous = a.getStatus();
        a.setTeacherFeedback(req.teacherFeedback().trim());
        a.setReviewedBy(actor.id());
        a.setReviewedAt(Instant.now());
        a.setStatus(VerseActivityStatus.REVIEWED);
        a.setStatusVersion(a.getStatusVersion() + 1);
        a = activityRepository.save(a);
        if (previous != VerseActivityStatus.REVIEWED) history(a.getId(), previous, VerseActivityStatus.REVIEWED, actor.id(), req.teacherFeedback().trim());
        auditService.record(actor.id(), actor.keycloakSubject(), "VERSE_ACTIVITY_REVIEWED", "VERSE_ACTIVITY", activityId.toString(), null,
                Map.of("studentId", a.getStudentId().toString(), "status", a.getStatus().name()), req.teacherFeedback());
        return toDto(a);
    }

    @Transactional
    public VerseActivityDto markPresented(CurrentUser actor, UUID activityId, PresentVerseActivityRequest req) {
        VerseActivity a = require(activityId);
        requireReviewer(actor, a);
        if (a.getStatus() == VerseActivityStatus.PRESENTED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This verse activity is already marked as presented.");
        }
        Integer order = req == null ? null : req.presentationOrder();
        if (order == null) {
            order = (int) activityRepository.countBySessionId(a.getSessionId()) + 1;
        } else if (order < 1) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "presentationOrder must be a positive integer.");
        }
        VerseActivityStatus previous = a.getStatus();
        a.setStatus(VerseActivityStatus.PRESENTED);
        a.setPresentedAt(Instant.now());
        a.setPresentedBy(actor.id());
        a.setPresentedOrder(order);
        a.setStatusVersion(a.getStatusVersion() + 1);
        a = activityRepository.save(a);
        history(a.getId(), previous, VerseActivityStatus.PRESENTED, actor.id(), "Presented in session");
        auditService.record(actor.id(), actor.keycloakSubject(), "VERSE_ACTIVITY_PRESENTED", "VERSE_ACTIVITY", activityId.toString(), null,
                Map.of("presentationOrder", order), null);
        return toDto(a);
    }

    private void requireReviewer(CurrentUser actor, VerseActivity a) {
        boolean teacher = actor.platformAdmin() || groupAccess.canTeachGroup(actor, a.getGroupId());
        boolean responsible = properties.getPolicy().isResponsibleCanReviewVerseActivity() && groupAccess.canCoordinateGroup(actor, a.getGroupId());
        if (!teacher && !responsible) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the session teacher or an authorized responsible can review verse activities.");
        }
    }

    private AyahInfo resolveAyah(UUID ayahId, UUID editionId, Integer surahNumber, Integer ayahNumber) {
        if (ayahId != null) {
            try { return quranService.requireAyahById(ayahId); }
            catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId does not reference an existing Quran ayah."); }
        }
        if (editionId == null || surahNumber == null || ayahNumber == null) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide ayahId or editionId with surahNumber and ayahNumber.");
        }
        try { return quranService.requireAyah(editionId, surahNumber, ayahNumber); }
        catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Quran reference does not resolve in the selected edition."); }
    }

    private VerseActivity require(UUID id) {
        return activityRepository.findById(id).orElseThrow(() -> ApiException.notFound("Verse activity"));
    }
    private void history(UUID activityId, VerseActivityStatus from, VerseActivityStatus to, UUID actorId, String note) {
        VerseActivityStatusHistory h = new VerseActivityStatusHistory();
        h.setActivityId(activityId);
        h.setFromStatus(from == null ? null : from.name());
        h.setToStatus(to.name());
        h.setChangedBy(actorId);
        h.setNote(note);
        historyRepository.save(h);
    }
    private VerseActivityDto toDto(VerseActivity a) {
        List<VerseActivityHistoryDto> hist = historyRepository.findByActivityIdOrderByCreatedAtAsc(a.getId()).stream()
                .map(verseActivityMapper::toHistoryDto).toList();
        String ayahText = null;
        try { ayahText = quranService.requireAyahById(a.getAyahId()).text(); } catch (ApiException ignored) { }
        return new VerseActivityDto(a.getId(), a.getSessionId(), a.getGroupId(), a.getStudentId(), a.getEditionId(), a.getAyahId(),
                a.getSurahNumber(), a.getAyahNumber(), ayahText,
                a.getActivityType() == null ? VerseActivityType.TADABBUR.name() : a.getActivityType().name(),
                readDefinitions(a.getDefinitionsJson()), readSections(a.getSectionsJson()),
                a.getSpeechText(), a.getReflectionText(), a.getStatus().name(), a.getSubmittedAt(),
                a.getTeacherFeedback(), a.getReviewedBy(), a.getReviewedAt(), a.getPresentedOrder(), a.getPresentedAt(), a.getPresentedBy(),
                a.getStatusVersion(), a.getCreatedAt(), a.getUpdatedAt(), hist);
    }

    private VerseActivityType parseType(String raw) {
        if (raw == null || raw.isBlank()) return VerseActivityType.TADABBUR;
        try {
            return VerseActivityType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "activityType must be TADABBUR or AYAH_STOPPED_ME.");
        }
    }

    private List<VerseDefinition> normalizeDefinitions(List<VerseDefinition> definitions) {
        if (definitions == null) return List.of();
        return definitions.stream()
                .filter(d -> d != null && d.term() != null && !d.term().isBlank() && d.meaning() != null && !d.meaning().isBlank())
                .map(d -> new VerseDefinition(d.term().trim(), d.meaning().trim()))
                .toList();
    }

    private List<VerseSection> normalizeSections(List<VerseSection> sections) {
        if (sections == null) return List.of();
        return sections.stream()
                .filter(s -> s != null && s.title() != null && !s.title().isBlank() && s.content() != null && !s.content().isBlank())
                .map(s -> new VerseSection(s.title().trim(), s.content().trim()))
                .toList();
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to serialize verse activity details", e);
        }
    }

    private List<VerseDefinition> readDefinitions(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<VerseDefinition>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<VerseSection> readSections(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<VerseSection>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
