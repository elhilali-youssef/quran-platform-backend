package com.example.quranplatform.recitation.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.recitation.dto.CorrectionDto;
import com.example.quranplatform.recitation.dto.CreateCorrectionRequest;
import com.example.quranplatform.recitation.dto.PatchCorrectionRequest;
import com.example.quranplatform.recitation.dto.StatusChangeRequest;
import com.example.quranplatform.recitation.dto.StatusHistoryDto;
import com.example.quranplatform.recitation.dto.TajweedRuleDto;
import com.example.quranplatform.recitation.dto.TajweedRuleRequest;
import com.example.quranplatform.recitation.entity.CorrectionStatus;
import com.example.quranplatform.recitation.entity.CorrectionStatusHistory;
import com.example.quranplatform.recitation.entity.RecitationCorrection;
import com.example.quranplatform.recitation.entity.TajweedRule;
import com.example.quranplatform.recitation.mapper.RecitationMapper;
import com.example.quranplatform.recitation.repository.CorrectionStatusHistoryRepository;
import com.example.quranplatform.recitation.repository.RecitationCorrectionRepository;
import com.example.quranplatform.recitation.repository.TajweedRuleRepository;
import com.example.quranplatform.recitation.service.RecitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RecitationServiceImpl implements RecitationService {
    private final RecitationCorrectionRepository correctionRepository;
    private final CorrectionStatusHistoryRepository historyRepository;
    private final TajweedRuleRepository ruleRepository;
    private final ClassroomInternalClient sessionService;
    private final AccessInternalClient groupAccess;
    private final AccessInternalClient userDirectory;
    private final QuranInternalClient quranService;
    private final OutboxService outboxService;
    private final AuditService auditService;
    private final AppProperties properties;
    private final RecitationMapper recitationMapper;

    // ---- Tajweed taxonomy ----
    @Transactional(readOnly = true)
    public List<TajweedRuleDto> listActiveRules() {
        return ruleRepository.findByActiveTrueOrderBySortOrderAscNameArAsc().stream().map(recitationMapper::toRuleDto).toList();
    }

    @Transactional(readOnly = true)
    public List<TajweedRuleDto> listAllRules(CurrentUser actor) {
        requireTaxonomyAdmin(actor);
        return ruleRepository.findAllByOrderBySortOrderAscNameArAsc().stream().map(recitationMapper::toRuleDto).toList();
    }

    @Transactional
    public TajweedRuleDto createRule(CurrentUser actor, TajweedRuleRequest req) {
        requireTaxonomyAdmin(actor);
        String code = req.code().trim().toUpperCase().replaceAll("[^A-Z0-9_]", "_");
        if (ruleRepository.findByCodeIgnoreCase(code).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT, "A Tajweed rule with this code already exists.");
        }
        validateRule(req, null);
        TajweedRule rule = new TajweedRule();
        applyRule(rule, req, code);
        rule = ruleRepository.save(rule);
        auditService.record(actor.id(), actor.keycloakSubject(), "TAJWEED_RULE_CREATED", "TAJWEED_RULE", rule.getId().toString(), null, recitationMapper.toRuleDto(rule), null);
        return recitationMapper.toRuleDto(rule);
    }

    @Transactional
    public TajweedRuleDto updateRule(CurrentUser actor, UUID ruleId, TajweedRuleRequest req) {
        requireTaxonomyAdmin(actor);
        TajweedRule rule = ruleRepository.findById(ruleId).orElseThrow(() -> ApiException.notFound("Tajweed rule"));
        TajweedRuleDto before = recitationMapper.toRuleDto(rule);
        validateRule(req, ruleId);
        String code = req.code().trim().toUpperCase().replaceAll("[^A-Z0-9_]", "_");
        ruleRepository.findByCodeIgnoreCase(code).filter(r -> !r.getId().equals(ruleId)).ifPresent(r -> {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT, "A Tajweed rule with this code already exists.");
        });
        applyRule(rule, req, code);
        rule = ruleRepository.save(rule);
        auditService.record(actor.id(), actor.keycloakSubject(), "TAJWEED_RULE_UPDATED", "TAJWEED_RULE", ruleId.toString(), before, recitationMapper.toRuleDto(rule), null);
        return recitationMapper.toRuleDto(rule);
    }

    private void requireTaxonomyAdmin(CurrentUser actor) {
        if (!actor.platformAdmin()) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Only platform administrators may maintain the canonical Tajweed taxonomy.");
    }
    private void validateRule(TajweedRuleRequest req, UUID selfId) {
        if (req.parentId() != null) {
            if (req.parentId().equals(selfId)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A Tajweed rule cannot be its own parent.");
            if (!ruleRepository.existsById(req.parentId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "parentId does not reference an existing rule.");
        }
    }
    private void applyRule(TajweedRule rule, TajweedRuleRequest req, String code) {
        rule.setCode(code);
        rule.setNameAr(req.nameAr().trim());
        rule.setNameEn(trimOrNull(req.nameEn()));
        rule.setNameFr(trimOrNull(req.nameFr()));
        rule.setDescription(trimOrNull(req.description()));
        rule.setParentId(req.parentId());
        rule.setCategory(trimOrNull(req.category()));
        rule.setActive(req.active() == null || req.active());
        rule.setTaxonomyVersion(req.taxonomyVersion() == null || req.taxonomyVersion().isBlank() ? "1.0" : req.taxonomyVersion().trim());
        rule.setSortOrder(req.sortOrder() == null ? 100 : req.sortOrder());
    }

    // ---- Corrections ----
    @Transactional
    public CorrectionDto create(CurrentUser actor, UUID sessionId, CreateCorrectionRequest req) {
        var session = sessionService.requireSession(sessionId);
        groupAccess.requireCanTeachGroup(actor, session.groupId());
        userDirectory.requireUser(req.studentId());
        if (!groupAccess.wasStudentInGroup(req.studentId(), session.groupId(), session.scheduledLocalDate())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "The student was not a member of this group on the session date.");
        }
        AyahInfo ayah;
        if (req.ayahId() != null) {
            try { ayah = quranService.requireAyahById(req.ayahId()); }
            catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId does not reference an existing Quran ayah."); }
            if (req.editionId() != null && !req.editionId().equals(ayah.editionId())) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId does not belong to the given editionId.");
            }
        } else {
            if (req.editionId() == null || req.surahNumber() == null || req.ayahNumber() == null) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide ayahId or editionId with surahNumber and ayahNumber.");
            }
            try { ayah = quranService.requireAyah(req.editionId(), req.surahNumber(), req.ayahNumber()); }
            catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Quran reference does not resolve in the selected edition."); }
        }
        validateRange(req.rangeEndSurahNumber(), req.rangeEndAyahNumber(), ayah, req.editionId() == null ? ayah.editionId() : req.editionId());
        if (req.tajweedRuleId() != null) requireActiveRule(req.tajweedRuleId());
        RecitationCorrection c = new RecitationCorrection();
        c.setStudentId(req.studentId());
        c.setSessionId(sessionId);
        c.setGroupId(session.groupId());
        c.setEditionId(ayah.editionId());
        c.setAyahId(ayah.id());
        c.setSurahNumber(ayah.surahNumber());
        c.setAyahNumber(ayah.ayahNumber());
        c.setRangeEndSurahNumber(req.rangeEndSurahNumber());
        c.setRangeEndAyahNumber(req.rangeEndAyahNumber());
        c.setTajweedRuleId(req.tajweedRuleId());
        c.setObservation(req.observation().trim());
        c.setExplanation(trimOrNull(req.explanation()));
        c.setPracticeRecommendation(trimOrNull(req.practiceRecommendation()));
        c.setStatus(CorrectionStatus.DRAFT);
        c.setCreatedBy(actor.id());
        c.setLastModifiedBy(actor.id());
        c = correctionRepository.save(c);
        recordHistory(c.getId(), null, CorrectionStatus.DRAFT, actor.id(), "Created as draft");
        auditService.record(actor.id(), actor.keycloakSubject(), "CORRECTION_CREATED", "RECITATION_CORRECTION", c.getId().toString(), null,
                Map.of("studentId", c.getStudentId().toString(), "sessionId", sessionId.toString(), "status", c.getStatus().name()), null);
        return toDto(c);
    }

    private void validateRange(Integer endSurah, Integer endAyah, AyahInfo start, UUID editionId) {
        if ((endSurah == null) != (endAyah == null)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Provide both rangeEndSurahNumber and rangeEndAyahNumber.");
        if (endSurah == null) return;
        try { quranService.requireAyah(editionId, endSurah, endAyah); }
        catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Range end does not resolve in the selected edition."); }
        boolean before = endSurah < start.surahNumber() || (endSurah == start.surahNumber() && endAyah < start.ayahNumber());
        if (before) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Range end must not be before the starting ayah.");
    }

    private TajweedRule requireActiveRule(UUID ruleId) {
        TajweedRule rule = ruleRepository.findById(ruleId).orElseThrow(() -> ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Tajweed rule does not exist."));
        if (!rule.isActive()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Tajweed rule is inactive.");
        return rule;
    }

    @Transactional(readOnly = true)
    public List<CorrectionDto> listMine(CurrentUser actor, String status) {
        return correctionRepository.findByStudentIdOrderByCreatedAtDesc(actor.id()).stream()
                .filter(c -> c.getStatus() != CorrectionStatus.DRAFT)
                .filter(c -> status == null || status.isBlank() || c.getStatus().name().equalsIgnoreCase(status))
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<CorrectionDto> listForStudent(CurrentUser actor, UUID studentId, String status) {
        userDirectory.requireUser(studentId);
        List<RecitationCorrection> all = correctionRepository.findByStudentIdOrderByCreatedAtDesc(studentId);
        List<RecitationCorrection> visible = new ArrayList<>();
        boolean sawGroup = false;
        boolean anyTeacher = false;
        boolean anyCoordinator = false;
        for (RecitationCorrection c : all) {
            boolean teacher = actor.platformAdmin() || groupAccess.canTeachGroup(actor, c.getGroupId());
            boolean coordinator = groupAccess.canCoordinateGroup(actor, c.getGroupId());
            if (teacher) {
                anyTeacher = true;
                visible.add(c);
            } else if (coordinator) {
                anyCoordinator = true;
                if (properties.getPolicy().isResponsibleCanViewCorrections() && c.getStatus() != CorrectionStatus.DRAFT) visible.add(c);
            }
            if (teacher || coordinator) sawGroup = true;
        }
        if (!sawGroup && !all.isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this student's corrections.");
        }
        if (anyCoordinator && !anyTeacher && !properties.getPolicy().isResponsibleCanViewCorrections()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Responsible users are not permitted to view corrections.");
        }
        return visible.stream()
                .filter(c -> status == null || status.isBlank() || c.getStatus().name().equalsIgnoreCase(status))
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<CorrectionDto> listForSession(CurrentUser actor, UUID sessionId) {
        var session = sessionService.requireSession(sessionId);
        groupAccess.requireCanViewGroup(actor, session.groupId());
        boolean teaching = actor.platformAdmin() || groupAccess.canTeachGroup(actor, session.groupId());
        boolean coordinator = groupAccess.canCoordinateGroup(actor, session.groupId()) && properties.getPolicy().isResponsibleCanViewCorrections();
        return correctionRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .filter(c -> teaching || (coordinator && c.getStatus() != CorrectionStatus.DRAFT) || (c.getStudentId().equals(actor.id()) && c.getStatus() != CorrectionStatus.DRAFT))
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CorrectionDto get(CurrentUser actor, UUID correctionId) {
        RecitationCorrection c = require(correctionId);
        boolean teacher = actor.platformAdmin() || groupAccess.canTeachGroup(actor, c.getGroupId());
        boolean coordinator = groupAccess.canCoordinateGroup(actor, c.getGroupId()) && properties.getPolicy().isResponsibleCanViewCorrections();
        boolean student = c.getStudentId().equals(actor.id());
        if (!(teacher || (coordinator && c.getStatus() != CorrectionStatus.DRAFT) || (student && c.getStatus() != CorrectionStatus.DRAFT))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this correction.");
        }
        return toDto(c);
    }

    @Transactional
    public CorrectionDto patch(CurrentUser actor, UUID correctionId, PatchCorrectionRequest req) {
        RecitationCorrection c = require(correctionId);
        requireTeacherOnCorrection(actor, c);
        if (c.getStatus() == CorrectionStatus.RESOLVED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Resolved corrections cannot be edited; reopen the correction first.");
        }
        if (req.ayahId() != null && !req.ayahId().equals(c.getAyahId())) {
            AyahInfo ayah;
            try { ayah = quranService.requireAyahById(req.ayahId()); }
            catch (ApiException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId does not reference an existing Quran ayah."); }
            if (!ayah.editionId().equals(c.getEditionId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "ayahId must belong to the correction's edition.");
            c.setAyahId(ayah.id());
            c.setSurahNumber(ayah.surahNumber());
            c.setAyahNumber(ayah.ayahNumber());
        }
        if (req.rangeEndSurahNumber() != null || req.rangeEndAyahNumber() != null) {
            AyahInfo start = quranService.requireAyahById(c.getAyahId());
            validateRange(req.rangeEndSurahNumber(), req.rangeEndAyahNumber(), start, c.getEditionId());
            c.setRangeEndSurahNumber(req.rangeEndSurahNumber());
            c.setRangeEndAyahNumber(req.rangeEndAyahNumber());
        }
        if (req.tajweedRuleId() != null) {
            if (req.tajweedRuleId().equals(new UUID(0, 0))) { c.setTajweedRuleId(null); }
            else c.setTajweedRuleId(requireActiveRule(req.tajweedRuleId()).getId());
        }
        if (req.observation() != null) {
            if (req.observation().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "observation must not be blank.");
            c.setObservation(req.observation().trim());
        }
        if (req.explanation() != null) c.setExplanation(trimOrNull(req.explanation()));
        if (req.practiceRecommendation() != null) c.setPracticeRecommendation(trimOrNull(req.practiceRecommendation()));
        c.setLastModifiedBy(actor.id());
        c = correctionRepository.save(c);
        auditService.record(actor.id(), actor.keycloakSubject(), "CORRECTION_UPDATED", "RECITATION_CORRECTION", correctionId.toString(), null,
                Map.of("status", c.getStatus().name()), null);
        return toDto(c);
    }

    @Transactional
    public CorrectionDto publish(CurrentUser actor, UUID correctionId) {
        RecitationCorrection c = require(correctionId);
        requireTeacherOnCorrection(actor, c);
        if (c.getStatus() != CorrectionStatus.DRAFT) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only draft corrections can be published.");
        if (c.getObservation() == null || c.getObservation().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Observation must not be blank before publishing.");
        transition(c, CorrectionStatus.OPEN, actor.id(), "Published to student");
        c.setPublishedAt(Instant.now());
        c.setPublishedBy(actor.id());
        c = correctionRepository.save(c);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("correctionId", c.getId().toString());
        payload.put("studentId", c.getStudentId().toString());
        payload.put("sessionId", c.getSessionId().toString());
        payload.put("groupId", c.getGroupId().toString());
        payload.put("surahNumber", c.getSurahNumber());
        payload.put("ayahNumber", c.getAyahNumber());
        outboxService.record("RECITATION_CORRECTION", c.getId().toString(), DomainEventType.CORRECTION_PUBLISHED.name(), payload,
                "correction-published:" + c.getId() + ":" + c.getStatusVersion());
        auditService.record(actor.id(), actor.keycloakSubject(), "CORRECTION_PUBLISHED", "RECITATION_CORRECTION", correctionId.toString(), null,
                Map.of("studentId", c.getStudentId().toString()), null);
        return toDto(c);
    }

    @Transactional
    public CorrectionDto recordPractice(CurrentUser actor, UUID correctionId, StatusChangeRequest req) {
        RecitationCorrection c = require(correctionId);
        boolean owner = c.getStudentId().equals(actor.id());
        boolean teacher = actor.platformAdmin() || groupAccess.canTeachGroup(actor, c.getGroupId());
        if (!owner && !teacher) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the student or a teacher can record practice.");
        if (c.getStatus() == CorrectionStatus.DRAFT) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Draft corrections cannot be practiced.");
        if (c.getStatus() == CorrectionStatus.RESOLVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Resolved corrections must be reopened before recording practice.");
        if (c.getStatus() == CorrectionStatus.OPEN) transition(c, CorrectionStatus.PRACTICED, actor.id(), req == null ? null : trimOrNull(req.note()));
        else recordHistory(c.getId(), CorrectionStatus.PRACTICED, CorrectionStatus.PRACTICED, actor.id(), req == null ? null : trimOrNull(req.note()));
        c.setLastPracticeAt(Instant.now());
        c.setLastPracticeBy(actor.id());
        c.setLastModifiedBy(actor.id());
        c = correctionRepository.save(c);
        auditService.record(actor.id(), actor.keycloakSubject(), "CORRECTION_PRACTICED", "RECITATION_CORRECTION", correctionId.toString(), null,
                Map.of("status", c.getStatus().name(), "studentId", c.getStudentId().toString()), null);
        return toDto(c);
    }

    @Transactional
    public CorrectionDto resolve(CurrentUser actor, UUID correctionId, StatusChangeRequest req) {
        RecitationCorrection c = require(correctionId);
        requireTeacherOnCorrection(actor, c);
        if (c.getStatus() == CorrectionStatus.DRAFT) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Publish the correction before resolving it.");
        if (c.getStatus() == CorrectionStatus.RESOLVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Correction is already resolved.");
        transition(c, CorrectionStatus.RESOLVED, actor.id(), req == null ? null : trimOrNull(req.note()));
        c.setResolvedBy(actor.id());
        c.setResolvedAt(Instant.now());
        c.setLastModifiedBy(actor.id());
        c = correctionRepository.save(c);
        auditService.record(actor.id(), actor.keycloakSubject(), "CORRECTION_RESOLVED", "RECITATION_CORRECTION", correctionId.toString(), null,
                Map.of("studentId", c.getStudentId().toString()), null);
        return toDto(c);
    }

    @Transactional
    public CorrectionDto reopen(CurrentUser actor, UUID correctionId, StatusChangeRequest req) {
        RecitationCorrection c = require(correctionId);
        requireTeacherOnCorrection(actor, c);
        if (c.getStatus() != CorrectionStatus.RESOLVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only resolved corrections can be reopened.");
        transition(c, CorrectionStatus.OPEN, actor.id(), req == null ? null : trimOrNull(req.note()));
        c.setResolvedBy(null);
        c.setResolvedAt(null);
        c.setLastModifiedBy(actor.id());
        c = correctionRepository.save(c);
        auditService.record(actor.id(), actor.keycloakSubject(), "CORRECTION_REOPENED", "RECITATION_CORRECTION", correctionId.toString(), null,
                Map.of("studentId", c.getStudentId().toString()), null);
        return toDto(c);
    }

    private void transition(RecitationCorrection c, CorrectionStatus next, UUID actorId, String note) {
        CorrectionStatus previous = c.getStatus();
        if (previous == next) return;
        c.setStatus(next);
        c.setStatusVersion(c.getStatusVersion() + 1);
        recordHistory(c.getId(), previous, next, actorId, note);
    }
    private void recordHistory(UUID correctionId, CorrectionStatus from, CorrectionStatus to, UUID actorId, String note) {
        CorrectionStatusHistory h = new CorrectionStatusHistory();
        h.setCorrectionId(correctionId);
        h.setFromStatus(from == null ? null : from.name());
        h.setToStatus(to.name());
        h.setChangedBy(actorId);
        h.setNote(note);
        historyRepository.save(h);
    }

    private RecitationCorrection require(UUID id) {
        return correctionRepository.findById(id).orElseThrow(() -> ApiException.notFound("Correction"));
    }
    private void requireTeacherOnCorrection(CurrentUser actor, RecitationCorrection c) {
        if (!(actor.platformAdmin() || groupAccess.canTeachGroup(actor, c.getGroupId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the session teacher or a platform administrator can perform this action.");
        }
    }

    private CorrectionDto toDto(RecitationCorrection c) {
        String ruleName = c.getTajweedRuleId() == null ? null : ruleRepository.findById(c.getTajweedRuleId()).map(TajweedRule::getNameAr).orElse(null);
        List<StatusHistoryDto> history = historyRepository.findByCorrectionIdOrderByCreatedAtAsc(c.getId()).stream()
                .map(recitationMapper::toHistoryDto).toList();
        return new CorrectionDto(c.getId(), c.getStudentId(), c.getSessionId(), c.getGroupId(), c.getEditionId(), c.getAyahId(),
                c.getSurahNumber(), c.getAyahNumber(), c.getRangeEndSurahNumber(), c.getRangeEndAyahNumber(), c.getTajweedRuleId(), ruleName,
                c.getObservation(), c.getExplanation(), c.getPracticeRecommendation(), c.getStatus().name(), c.getPublishedAt(), c.getPublishedBy(),
                c.getResolvedBy(), c.getResolvedAt(), c.getCreatedBy(), c.getLastModifiedBy(), c.getLastPracticeAt(), c.getLastPracticeBy(),
                c.getStatusVersion(), c.getCreatedAt(), c.getUpdatedAt(), history);
    }
    private String trimOrNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
