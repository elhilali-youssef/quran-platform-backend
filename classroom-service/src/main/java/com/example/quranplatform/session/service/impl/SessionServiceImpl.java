package com.example.quranplatform.session.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.session.dto.CancelRequest;
import com.example.quranplatform.session.dto.CreateSessionRequest;
import com.example.quranplatform.session.dto.PatchSessionRequest;
import com.example.quranplatform.session.dto.QuranRefDto;
import com.example.quranplatform.session.dto.QuranRefRequest;
import com.example.quranplatform.session.dto.SessionDto;
import com.example.quranplatform.session.dto.SessionHistoryDto;
import com.example.quranplatform.session.dto.SummaryDto;
import com.example.quranplatform.session.dto.SummaryRequest;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionChangeHistory;
import com.example.quranplatform.session.entity.SessionQuranReference;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.entity.SessionSummary;
import com.example.quranplatform.session.mapper.SessionMapper;
import com.example.quranplatform.session.repository.SessionChangeHistoryRepository;
import com.example.quranplatform.session.repository.SessionQuranReferenceRepository;
import com.example.quranplatform.session.repository.SessionRepository;
import com.example.quranplatform.session.repository.SessionSummaryRepository;
import com.example.quranplatform.session.service.MeetingProvider;
import com.example.quranplatform.quran.service.QuranReferenceLookup;
import com.example.quranplatform.session.service.SessionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SessionServiceImpl implements SessionService {
    private final SessionRepository repository;
    private final SessionChangeHistoryRepository historyRepository;
    private final SessionSummaryRepository summaryRepository;
    private final SessionQuranReferenceRepository quranReferenceRepository;
    private final AccessInternalClient access;
    private final MeetingProvider meetingProvider;
    private final QuranReferenceLookup quranReferenceLookup;
    private final AuditService auditService;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;
    private final AppProperties properties;
    private final SessionMapper sessionMapper;

    public SessionDto toDto(Session s) {
        return sessionMapper.toDto(s);
    }

    @Transactional
    public SessionDto createOneOff(CurrentUser actor, UUID groupId, CreateSessionRequest req) {
        access.requireCanTeachGroup(actor, groupId);
        var group = access.requireActiveGroup(groupId);
        validateTimes(req.scheduledStartAt(), req.scheduledEndAt());
        String tz = validateTimezone(req.timezone() == null || req.timezone().isBlank() ? group.timezone() : req.timezone());
        String meet = meetingProvider.validateAndNormalizeUrl(req.meetUrl());
        Session s = new Session();
        s.setGroupId(groupId);
        s.setScheduledStartAt(req.scheduledStartAt());
        s.setScheduledEndAt(req.scheduledEndAt());
        s.setTimezone(tz);
        s.setTopic(req.topic());
        s.setObjectives(req.objectives());
        s.setMeetUrl(meet);
        s.setMeetSpaceResourceName(req.meetSpaceResourceName());
        s.setStatus(SessionStatus.PLANNED);
        s.setCreatedBy(actor.id());
        s.setVerseActivityEnabled(Boolean.TRUE.equals(req.verseActivityEnabled()));
        if (s.isVerseActivityEnabled()) {
            s.setVerseActivityDeadline(req.verseActivityDeadline() == null
                    ? req.scheduledStartAt().minusSeconds(properties.getPolicy().getDefaultVerseActivityDeadlineHours() * 3600L)
                    : req.verseActivityDeadline());
        }
        Session saved = repository.save(s);
        recordHistory(saved.getId(), actor.id(), "CREATED", null, toDto(saved), null);
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_CREATED", "SESSION", saved.getId().toString(), null, toDto(saved), null);
        publishEvent(saved, DomainEventType.SESSION_CREATED, "created");
        return toDto(saved);
    }

    /** Used by the schedule generator. Idempotent by generationKey. */
    @Transactional
    public Session createGeneratedOccurrence(UUID groupId, UUID scheduleId, Instant startAt, Instant endAt,
                                             String timezone, String defaultTopic, String meetUrl, String generationKey, UUID createdBy) {
        var existing = repository.findByGenerationKey(generationKey);
        if (existing.isPresent()) return existing.get();
        Session s = new Session();
        s.setGroupId(groupId);
        s.setScheduleId(scheduleId);
        s.setScheduledStartAt(startAt);
        s.setScheduledEndAt(endAt);
        s.setTimezone(timezone);
        s.setTopic(defaultTopic);
        s.setMeetUrl(meetUrl);
        s.setStatus(SessionStatus.PLANNED);
        s.setCreatedBy(createdBy);
        s.setGenerationKey(generationKey);
        return repository.save(s);
    }

    @Transactional(readOnly = true)
    public Session requireSession(UUID sessionId) {
        return repository.findById(sessionId).orElseThrow(() -> ApiException.notFound("Session"));
    }

    @Transactional(readOnly = true)
    public Session requireVisibleSession(CurrentUser actor, UUID sessionId) {
        Session s = requireSession(sessionId);
        if (!canViewSession(actor, s)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this session.");
        }
        return s;
    }

    @Transactional(readOnly = true)
    public boolean canViewSession(CurrentUser actor, Session s) {
        if (actor.platformAdmin()) return true;
        if (access.canViewGroup(actor, s.getGroupId())) return true;
        // Former students keep read access to historical sessions in their former group.
        LocalDate sessionDate = s.scheduledLocalDate();
        return access.wasStudentInGroup(actor.id(), s.getGroupId(), sessionDate);
    }

    @Transactional(readOnly = true)
    public SessionDto get(CurrentUser actor, UUID sessionId) {
        Session s = requireVisibleSession(actor, sessionId);
        return toDto(s);
    }

    @Transactional(readOnly = true)
    public Page<SessionDto> listForGroup(CurrentUser actor, UUID groupId, Instant from, Instant to, SessionStatus status, Pageable pageable) {
        access.requireCanViewGroup(actor, groupId);
        Specification<Session> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("groupId"), groupId));
            if (from != null) predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledStartAt"), from));
            if (to != null) predicates.add(cb.lessThanOrEqualTo(root.get("scheduledStartAt"), to));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return repository.findAll(spec, pageable).map(this::toDto);
    }

    @Transactional(readOnly = true)
    public List<SessionDto> upcomingFor(CurrentUser actor, int limit) {
        List<UUID> groupIds = access.accessibleGroupIds(actor, LocalDate.now());
        if (groupIds.isEmpty()) return List.of();
        return repository.findUpcoming(groupIds, Instant.now(), List.of(SessionStatus.PLANNED, SessionStatus.PUBLISHED, SessionStatus.LIVE),
                org.springframework.data.domain.PageRequest.of(0, limit)).stream().map(this::toDto).toList();
    }

    @Transactional
    public SessionDto publish(CurrentUser actor, UUID sessionId) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        if (s.getStatus() != SessionStatus.PLANNED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only planned sessions can be published.");
        }
        SessionDto before = toDto(s);
        s.setStatus(SessionStatus.PUBLISHED);
        s.setPublishedAt(Instant.now());
        Session saved = repository.save(s);
        recordHistory(sessionId, actor.id(), "PUBLISHED", before, toDto(saved), null);
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_PUBLISHED", "SESSION", sessionId.toString(), before, toDto(saved), null);
        publishEvent(saved, DomainEventType.SESSION_PUBLISHED, "published-" + saved.getVersion() + "-" + System.nanoTime());
        return toDto(saved);
    }

    @Transactional
    public SessionDto startLive(CurrentUser actor, UUID sessionId) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        if (s.getStatus() != SessionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only published sessions can go live.");
        }
        s.setStatus(SessionStatus.LIVE);
        Session saved = repository.save(s);
        recordHistory(sessionId, actor.id(), "STARTED_LIVE", null, toDto(saved), null);
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_LIVE", "SESSION", sessionId.toString(), null, Map.of("status", "LIVE"), null);
        return toDto(saved);
    }

    @Transactional
    public SessionDto complete(CurrentUser actor, UUID sessionId, String reason) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        if (s.getStatus() != SessionStatus.LIVE) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only live sessions can be completed.");
        }
        SessionDto before = toDto(s);
        s.setStatus(SessionStatus.COMPLETED);
        Session saved = repository.save(s);
        recordHistory(sessionId, actor.id(), "COMPLETED", before, toDto(saved), reason);
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_COMPLETED", "SESSION", sessionId.toString(), before, toDto(saved), reason);
        return toDto(saved);
    }

    @Transactional
    public SessionDto cancel(CurrentUser actor, UUID sessionId, CancelRequest req) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        if (s.getStatus() != SessionStatus.PLANNED && s.getStatus() != SessionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only planned or published sessions can be cancelled.");
        }
        SessionDto before = toDto(s);
        s.setStatus(SessionStatus.CANCELLED);
        s.setCancelledAt(Instant.now());
        s.setCancellationReason(req == null ? null : req.reason());
        Session saved = repository.save(s);
        recordHistory(sessionId, actor.id(), "CANCELLED", before, toDto(saved), req == null ? null : req.reason());
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_CANCELLED", "SESSION", sessionId.toString(), before, toDto(saved), req == null ? null : req.reason());
        publishEvent(saved, DomainEventType.SESSION_CANCELLED, "cancelled-" + saved.getVersion() + "-" + System.nanoTime());
        return toDto(saved);
    }

    @Transactional
    public SessionDto patch(CurrentUser actor, UUID sessionId, PatchSessionRequest req) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        if (s.getStatus() == SessionStatus.CANCELLED || s.getStatus() == SessionStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Cancelled or completed sessions cannot be edited.");
        }
        SessionDto before = toDto(s);
        boolean timeChanged = false;
        boolean meetChanged = false;
        boolean detailsChanged = false;
        if (req.topic() != null && !Objects.equals(req.topic(), s.getTopic())) { s.setTopic(req.topic()); detailsChanged = true; }
        if (req.objectives() != null && !Objects.equals(req.objectives(), s.getObjectives())) { s.setObjectives(req.objectives()); detailsChanged = true; }
        if (req.scheduledStartAt() != null && !req.scheduledStartAt().equals(s.getScheduledStartAt())) { s.setScheduledStartAt(req.scheduledStartAt()); timeChanged = true; }
        if (req.scheduledEndAt() != null && !req.scheduledEndAt().equals(s.getScheduledEndAt())) { s.setScheduledEndAt(req.scheduledEndAt()); timeChanged = true; }
        if (req.timezone() != null && !req.timezone().isBlank()) {
            String tz = validateTimezone(req.timezone());
            if (!tz.equals(s.getTimezone())) { s.setTimezone(tz); timeChanged = true; }
        }
        if (timeChanged) validateTimes(s.getScheduledStartAt(), s.getScheduledEndAt());
        if (req.meetUrl() != null) {
            String meet = meetingProvider.validateAndNormalizeUrl(req.meetUrl());
            if (!Objects.equals(meet, s.getMeetUrl())) { s.setMeetUrl(meet); meetChanged = true; }
        }
        if (req.meetSpaceResourceName() != null && !Objects.equals(req.meetSpaceResourceName(), s.getMeetSpaceResourceName())) {
            s.setMeetSpaceResourceName(req.meetSpaceResourceName()); detailsChanged = true;
        }
        if (req.verseActivityEnabled() != null && req.verseActivityEnabled() != s.isVerseActivityEnabled()) {
            s.setVerseActivityEnabled(req.verseActivityEnabled()); detailsChanged = true;
        }
        if (req.verseActivityDeadline() != null) {
            if (!req.verseActivityDeadline().equals(s.getVerseActivityDeadline())) { s.setVerseActivityDeadline(req.verseActivityDeadline()); detailsChanged = true; }
        }
        if (req.quranReferences() != null) {
            quranReferenceRepository.deleteBySessionId(sessionId);
            quranReferenceRepository.flush();
            for (QuranRefRequest ref : req.quranReferences()) {
                var resolved = quranReferenceLookup.resolve(ref.editionId(), ref.surahNumber(), ref.ayahNumber());
                SessionQuranReference entity = new SessionQuranReference();
                entity.setSessionId(sessionId);
                entity.setAyahId(resolved.ayahId());
                entity.setEditionId(resolved.editionId());
                entity.setSurahNumber(resolved.surahNumber());
                entity.setAyahNumber(resolved.ayahNumber());
                entity.setNote(ref.note());
                quranReferenceRepository.save(entity);
            }
            detailsChanged = true;
        }
        Session saved = repository.save(s);
        SessionDto after = toDto(saved);
        if (timeChanged || meetChanged || detailsChanged) {
            String changeType = timeChanged ? "RESCHEDULED" : (meetChanged ? "MEET_URL_CHANGED" : "UPDATED");
            recordHistory(sessionId, actor.id(), changeType, before, after, req.reason());
            auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_CHANGED", "SESSION", sessionId.toString(), before, after, req.reason());
            if (timeChanged) publishEvent(saved, DomainEventType.SESSION_POSTPONED, "changed-" + saved.getVersion() + "-" + System.nanoTime());
            if (detailsChanged) publishEvent(saved, DomainEventType.SESSION_CHANGED, "details-" + saved.getVersion() + "-" + System.nanoTime());
            if (meetChanged) publishEvent(saved, DomainEventType.MEET_LINK_CHANGED, "meet-" + saved.getVersion() + "-" + System.nanoTime());
        }
        return after;
    }

    @Transactional(readOnly = true)
    public List<SessionHistoryDto> history(CurrentUser actor, UUID sessionId) {
        Session s = requireVisibleSession(actor, sessionId);
        boolean teachingOrAdmin = actor.platformAdmin() || access.canTeachGroup(actor, s.getGroupId());
        if (!teachingOrAdmin) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only teachers can view session change history.");
        }
        return historyRepository.findBySessionIdOrderByCreatedAtDesc(sessionId).stream()
                .map(h -> new SessionHistoryDto(h.getId(), h.getChangedBy(), h.getChangeType(), h.getBeforeJson(), h.getAfterJson(), h.getReason(), h.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<QuranRefDto> quranReferences(CurrentUser actor, UUID sessionId) {
        requireVisibleSession(actor, sessionId);
        return quranReferenceRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .map(r -> new QuranRefDto(r.getId(), r.getAyahId(), r.getEditionId(), r.getSurahNumber(), r.getAyahNumber(), r.getNote()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SummaryDto summary(CurrentUser actor, UUID sessionId) {
        Session s = requireVisibleSession(actor, sessionId);
        SessionSummary summary = summaryRepository.findBySessionId(sessionId).orElse(null);
        if (summary == null) return null;
        boolean teaching = actor.platformAdmin() || access.canTeachGroup(actor, s.getGroupId());
        if (summary.getStatus() != SessionSummary.SummaryStatus.PUBLISHED && !teaching) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCodes.NOT_FOUND, "Session summary is not published.");
        }
        return toSummaryDto(summary);
    }

    @Transactional
    public SummaryDto upsertSummary(CurrentUser actor, UUID sessionId, SummaryRequest req) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        SessionSummary summary = summaryRepository.findBySessionId(sessionId).orElseGet(() -> {
            SessionSummary newSummary = new SessionSummary();
            newSummary.setSessionId(sessionId);
            newSummary.setCreatedBy(actor.id());
            return newSummary;
        });
        if (summary.getStatus() == SessionSummary.SummaryStatus.PUBLISHED) {
            // Editing a published summary keeps its published status and records audit; publishing again is a deliberate update.
            summary.setSummaryText(req.summaryText());
            summary.setLessonNotes(req.lessonNotes());
        } else {
            summary.setSummaryText(req.summaryText());
            summary.setLessonNotes(req.lessonNotes());
            summary.setStatus(SessionSummary.SummaryStatus.DRAFT);
        }
        SessionSummary saved = summaryRepository.save(summary);
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_SUMMARY_SAVED", "SESSION", sessionId.toString(), null, toSummaryDto(saved), null);
        return toSummaryDto(saved);
    }

    @Transactional
    public SummaryDto publishSummary(CurrentUser actor, UUID sessionId) {
        Session s = requireSession(sessionId);
        access.requireCanTeachGroup(actor, s.getGroupId());
        SessionSummary summary = summaryRepository.findBySessionId(sessionId).orElseThrow(() ->
                new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Save the session summary before publishing it."));
        if (summary.getSummaryText() == null || summary.getSummaryText().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Summary text must not be blank.");
        }
        SummaryDto before = toSummaryDto(summary);
        summary.setStatus(SessionSummary.SummaryStatus.PUBLISHED);
        summary.setPublishedAt(Instant.now());
        summary.setPublishedBy(actor.id());
        SessionSummary saved = summaryRepository.save(summary);
        auditService.record(actor.id(), actor.keycloakSubject(), "SESSION_SUMMARY_PUBLISHED", "SESSION", sessionId.toString(), before, toSummaryDto(saved), null);
        outboxService.record("SESSION", sessionId.toString(), DomainEventType.SESSION_SUMMARY_PUBLISHED.name(),
                eventPayload(s, Map.of("summaryId", saved.getId().toString(), "summaryTitle", summaryTitle(s))),
                "summary-published:" + sessionId + ":" + saved.getVersion() + ":" + System.nanoTime());
        return toSummaryDto(saved);
    }

    @Transactional
    public void markAttendanceFinalized(UUID sessionId, UUID actorId) {
        Session s = requireSession(sessionId);
        if (s.getStatus() == SessionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Cancelled sessions cannot have finalized attendance.");
        }
        s.setAttendanceFinalizedAt(Instant.now());
        s.setAttendanceFinalizedBy(actorId);
        repository.save(s);
    }

    @Transactional
    private void updateVerseActivitySettings(UUID sessionId, boolean enabled, Instant deadline) {
        Session s = requireSession(sessionId);
        s.setVerseActivityEnabled(enabled);
        s.setVerseActivityDeadline(deadline);
        repository.save(s);
    }

    private void publishEvent(Session s, DomainEventType type, String suffix) {
        Map<String, Object> extra = new LinkedHashMap<>();
        if (type == DomainEventType.MEET_LINK_CHANGED) extra.put("meetUrl", s.getMeetUrl() == null ? "" : s.getMeetUrl());
        if (type == DomainEventType.SESSION_CANCELLED && s.getCancellationReason() != null) extra.put("reason", s.getCancellationReason());
        outboxService.record("SESSION", s.getId().toString(), type.name(), eventPayload(s, extra),
                type.name().toLowerCase() + ":" + s.getId() + ":" + suffix);
    }

    private Map<String, Object> eventPayload(Session s, Map<String, Object> extra) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sessionId", s.getId().toString());
        payload.put("groupId", s.getGroupId().toString());
        payload.put("topic", s.getTopic() == null ? "Session" : s.getTopic());
        payload.put("scheduledStartAt", s.getScheduledStartAt().toString());
        payload.put("timezone", s.getTimezone());
        payload.put("meetUrl", s.getMeetUrl() == null ? "" : s.getMeetUrl());
        payload.putAll(extra);
        return payload;
    }

    private String summaryTitle(Session s) {
        return s.getTopic() == null || s.getTopic().isBlank() ? "Session summary" : s.getTopic();
    }

    private void recordHistory(UUID sessionId, UUID changedBy, String changeType, Object before, Object after, String reason) {
        SessionChangeHistory h = new SessionChangeHistory();
        h.setSessionId(sessionId);
        h.setChangedBy(changedBy);
        h.setChangeType(changeType);
        h.setBeforeJson(toJson(before));
        h.setAfterJson(toJson(after));
        h.setReason(reason);
        historyRepository.save(h);
    }

    private String toJson(Object value) {
        if (value == null) return null;
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { return "{\"unserializable\":true}"; }
    }

    private void validateTimes(Instant start, Instant end) {
        if (start == null || end == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "scheduledStartAt and scheduledEndAt are required.");
        if (!end.isAfter(start)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "scheduledEndAt must be after scheduledStartAt.");
    }

    private String validateTimezone(String timezone) {
        try { return ZoneId.of(timezone).getId(); }
        catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Invalid IANA timezone."); }
    }

    private SummaryDto toSummaryDto(SessionSummary s) {
        return new SummaryDto(s.getId(), s.getSessionId(), s.getSummaryText(), s.getLessonNotes(), s.getStatus().name(),
                s.getPublishedAt(), s.getPublishedBy(), s.getCreatedBy(), s.getUpdatedAt());
    }
}
