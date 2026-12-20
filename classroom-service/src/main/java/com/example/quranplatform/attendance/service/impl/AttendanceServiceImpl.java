package com.example.quranplatform.attendance.service.impl;

import com.example.quranplatform.attendance.dto.AbsenceFollowupDto;
import com.example.quranplatform.attendance.dto.AbsenceScanResultDto;
import com.example.quranplatform.attendance.dto.AttendanceExportDownloadDto;
import com.example.quranplatform.attendance.dto.AttendanceExportDto;
import com.example.quranplatform.attendance.dto.AttendanceRecordDto;
import com.example.quranplatform.attendance.dto.AttendanceRecordInput;
import com.example.quranplatform.attendance.dto.BulkAttendanceMarkRequest;
import com.example.quranplatform.attendance.dto.GroupAttendanceDto;
import com.example.quranplatform.attendance.dto.PatchAbsenceFollowupRequest;
import com.example.quranplatform.attendance.dto.PatchAttendanceRequest;
import com.example.quranplatform.attendance.dto.SessionAttendanceDto;
import com.example.quranplatform.attendance.dto.StudentAttendanceSummary;
import com.example.quranplatform.attendance.entity.AbsenceFollowup;
import com.example.quranplatform.attendance.entity.AbsenceFollowupStatus;
import com.example.quranplatform.attendance.entity.AbsenceTriggerType;
import com.example.quranplatform.attendance.entity.AttendanceExport;
import com.example.quranplatform.attendance.entity.AttendanceRecord;
import com.example.quranplatform.attendance.entity.AttendanceStatus;
import com.example.quranplatform.attendance.repository.AbsenceFollowupRepository;
import com.example.quranplatform.attendance.repository.AttendanceExportRepository;
import com.example.quranplatform.attendance.repository.AttendanceRecordRepository;
import com.example.quranplatform.attendance.service.AttendancePngRenderer;
import com.example.quranplatform.attendance.service.AttendanceService;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.group.dto.GroupInfo;
import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.repository.SessionRepository;
import com.example.quranplatform.session.service.SessionService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AttendanceServiceImpl implements AttendanceService {
    private static final Logger log = LoggerFactory.getLogger(AttendanceServiceImpl.class);
    private final AttendanceRecordRepository recordRepository;
    private final AttendanceExportRepository exportRepository;
    private final AbsenceFollowupRepository followupRepository;
    private final SessionService sessionService;
    private final SessionRepository sessionRepository;
    private final AccessInternalClient groupAccess;
    private final AccessInternalClient userDirectory;
    private final ObjectStorage objectStorage;
    private final AttendancePngRenderer pngRenderer;
    private final AuditService auditService;
    private final OutboxService outboxService;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    // ---- Authorization ----
    private boolean canManageAttendance(CurrentUser actor, Session session) {
        if (actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, session.getGroupId())) return true;
        return properties.getPolicy().isTeacherCanMarkAttendance() && groupAccess.canTeachGroup(actor, session.getGroupId());
    }

    private void requireCanManage(CurrentUser actor, Session session) {
        if (!canManageAttendance(actor, session)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You are not allowed to manage attendance for this session.");
        }
    }

    // ---- Session attendance ----
    @Transactional
    public SessionAttendanceDto markBulk(CurrentUser actor, UUID sessionId, BulkAttendanceMarkRequest req) {
        Session session = sessionService.requireSession(sessionId);
        requireCanManage(actor, session);
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Attendance cannot be recorded for a cancelled session.");
        }
        if (session.getAttendanceFinalizedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Attendance for this session is finalized and immutable.");
        }
        if (!properties.getPolicy().isAllowPartialAttendance() && req.records().stream().anyMatch(r -> r.status() == AttendanceStatus.PARTIAL)) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "PARTIAL attendance is disabled by platform policy.");
        }
        LocalDate sessionDate = session.scheduledLocalDate();
        Set<UUID> seen = new HashSet<>();
        for (AttendanceRecordInput in : req.records()) {
            if (!seen.add(in.studentId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Duplicate studentId in attendance payload: " + in.studentId());
            if (!groupAccess.wasStudentInGroup(in.studentId(), session.getGroupId(), sessionDate)) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Student " + in.studentId() + " was not a member of this group on the session date.");
            }
        }
        Instant now = Instant.now();
        for (AttendanceRecordInput in : req.records()) {
            AttendanceRecord r = recordRepository.findBySessionIdAndStudentId(sessionId, in.studentId()).orElse(null);
            String note = in.note() == null || in.note().isBlank() ? null : in.note().trim();
            if (r == null) {
                r = new AttendanceRecord();
                r.setSessionId(sessionId);
                r.setGroupId(session.getGroupId());
                r.setStudentId(in.studentId());
                r.setStatus(in.status());
                r.setNote(note);
                r.setRecordedBy(actor.id());
                r.setRecordedAt(now);
                recordRepository.save(r);
            } else {
                if (r.getStatus() != in.status() || !java.util.Objects.equals(r.getNote(), note)) {
                    r.setStatus(in.status());
                    r.setNote(note);
                    r.setUpdatedBy(actor.id());
                    recordRepository.save(r);
                }
            }
        }
        auditService.record(actor.id(), actor.keycloakSubject(), "ATTENDANCE_MARKED", "SESSION", sessionId.toString(), null,
                Map.of("groupId", session.getGroupId().toString(), "recordCount", req.records().size()), null);
        return buildSessionAttendance(actor, session, false);
    }

    @Transactional(readOnly = true)
    public SessionAttendanceDto getSessionAttendance(CurrentUser actor, UUID sessionId) {
        Session session = sessionService.requireSession(sessionId);
        sessionService.requireVisibleSession(actor, sessionId);
        boolean manage = canManageAttendance(actor, session) || actor.platformAdmin() || groupAccess.canTeachGroup(actor, session.getGroupId());
        if (!manage) {
            // Students/former students may only see their own record.
            AttendanceRecord own = recordRepository.findBySessionIdAndStudentId(sessionId, actor.id()).orElse(null);
            List<AttendanceRecordDto> records = new ArrayList<>();
            boolean member = groupAccess.wasStudentInGroup(actor.id(), session.getGroupId(), session.scheduledLocalDate());
            if (own != null) records.add(toRecordDto(own, userDirectory.getUser(own.getStudentId())));
            else if (member) records.add(new AttendanceRecordDto(null, actor.id(), userDirectory.getUser(actor.id()) == null ? null : userDirectory.getUser(actor.id()).fullName(), "NOT_MARKED", null, null, null, null, null));
            int marked = own == null ? 0 : 1;
            Map<String, Integer> counts = new LinkedHashMap<>();
            if (own != null) counts.merge(own.getStatus().name(), 1, Integer::sum);
            return new SessionAttendanceDto(sessionId, session.getGroupId(), session.getAttendanceFinalizedAt() != null,
                    session.getAttendanceFinalizedAt(), session.getAttendanceFinalizedBy(), member ? 1 : 0, marked,
                    member ? 1 - marked : 0, counts, records);
        }
        return buildSessionAttendance(actor, session, false);
    }

    private SessionAttendanceDto buildSessionAttendance(CurrentUser actor, Session session, boolean includeAll) {
        List<AttendanceRecord> existing = recordRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());
        Map<UUID, AttendanceRecord> byStudent = new HashMap<>();
        for (AttendanceRecord r : existing) byStudent.put(r.getStudentId(), r);
        // Union of active students at session date and students with records.
        Set<UUID> studentIds = new LinkedHashSet<>();
        LocalDate date = session.scheduledLocalDate();
        studentIds.addAll(groupAccess.activeStudentIds(session.getGroupId(), date));
        studentIds.addAll(byStudent.keySet());
        if (!includeAll) {
            // Respect the includeAll flag only if needed; for managers we include the full roster.
        }
        List<UUID> ordered = new ArrayList<>(studentIds);
        Map<UUID, UserSummary> summaries = userDirectory.getSummaries(ordered);
        ordered.sort(Comparator.comparing(u -> {
            UserSummary s = summaries.get(u);
            return s == null || s.fullName() == null ? "" : s.fullName();
        }));
        List<AttendanceRecordDto> records = new ArrayList<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        int markedCount = 0;
        for (UUID sid : ordered) {
            UserSummary summary = summaries.get(sid);
            String name = summary == null ? null : summary.fullName();
            AttendanceRecord r = byStudent.get(sid);
            if (r == null) {
                records.add(new AttendanceRecordDto(null, sid, name, "NOT_MARKED", null, null, null, null, null));
            } else {
                markedCount++;
                counts.merge(r.getStatus().name(), 1, Integer::sum);
                records.add(toRecordDto(r, summary));
            }
        }
        return new SessionAttendanceDto(session.getId(), session.getGroupId(), session.getAttendanceFinalizedAt() != null,
                session.getAttendanceFinalizedAt(), session.getAttendanceFinalizedBy(), ordered.size(), markedCount,
                ordered.size() - markedCount, counts, records);
    }

    @Transactional
    public SessionAttendanceDto finalizeAttendance(CurrentUser actor, UUID sessionId) {
        Session session = sessionService.requireSession(sessionId);
        requireCanManage(actor, session);
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Cancelled sessions cannot have finalized attendance.");
        }
        if (session.getAttendanceFinalizedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Attendance for this session is already finalized.");
        }
        SessionAttendanceDto sheet = buildSessionAttendance(actor, session, false);
        if (sheet.records().stream().anyMatch(r -> "NOT_MARKED".equals(r.status()))) {
            List<UUID> unmarked = sheet.records().stream().filter(r -> "NOT_MARKED".equals(r.status())).map(AttendanceRecordDto::studentId).toList();
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Every student on the session roster must be marked before finalizing. Unmarked students: " + unmarked);
        }
        if (sheet.totalStudents() == 0) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "This session has no enrolled students to finalize.");
        }
        sessionService.markAttendanceFinalized(sessionId, actor.id());
        session = sessionService.requireSession(sessionId);
        auditService.record(actor.id(), actor.keycloakSubject(), "ATTENDANCE_FINALIZED", "SESSION", sessionId.toString(), null,
                Map.of("groupId", session.getGroupId().toString(), "markedCount", sheet.markedCount()), null);
        return buildSessionAttendance(actor, session, false);
    }

    @Transactional
    public AttendanceRecordDto patchRecord(CurrentUser actor, UUID attendanceId, PatchAttendanceRequest req) {
        AttendanceRecord r = recordRepository.findById(attendanceId).orElseThrow(() -> ApiException.notFound("Attendance record"));
        Session session = sessionService.requireSession(r.getSessionId());
        requireCanManage(actor, session);
        if (session.getAttendanceFinalizedAt() != null) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Finalized attendance is immutable. Reopen is not permitted in the MVP.");
        }
        if (req.status() == AttendanceStatus.PARTIAL && !properties.getPolicy().isAllowPartialAttendance()) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "PARTIAL attendance is disabled by platform policy.");
        }
        Map<String, Object> before = Map.of("status", r.getStatus().name(), "note", r.getNote() == null ? "" : r.getNote());
        r.setStatus(req.status());
        r.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
        r.setUpdatedBy(actor.id());
        r = recordRepository.save(r);
        auditService.record(actor.id(), actor.keycloakSubject(), "ATTENDANCE_UPDATED", "ATTENDANCE_RECORD", r.getId().toString(),
                before, Map.of("status", r.getStatus().name(), "note", r.getNote() == null ? "" : r.getNote()), null);
        return toRecordDto(r, userDirectory.getUser(r.getStudentId()));
    }

    // ---- Group summary ----
    @Transactional(readOnly = true)
    public GroupAttendanceDto groupAttendance(CurrentUser actor, UUID groupId, LocalDate from, LocalDate to) {
        GroupInfo group = groupAccess.findInfo(groupId);
        if (group == null) throw ApiException.notFound("Group");
        if (!(actor.platformAdmin() || groupAccess.canTeachGroup(actor, groupId) || groupAccess.canCoordinateGroup(actor, groupId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only teachers or coordinators can view group attendance summaries.");
        }
        if (from == null || to == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "from and to query parameters are required (ISO dates).");
        if (to.isBefore(from)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "to must not be before from.");
        if (Duration.between(from.atStartOfDay(), to.plusDays(1).atStartOfDay()).toDays() > 366) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "The date range may not exceed 366 days.");
        }
        ZoneId zone = ZoneId.of(group.timezone());
        Instant fromInstant = from.atStartOfDay(zone).toInstant();
        Instant toInstant = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<Session> all = sessionRepository.findByGroupIdAndScheduledStartAtBetweenOrderByScheduledStartAtAsc(groupId, fromInstant, toInstant);
        List<Session> held = all.stream().filter(s -> s.getStatus() != SessionStatus.CANCELLED).toList();
        int cancelled = all.size() - held.size();
        Set<UUID> heldIds = new HashSet<>();
        for (Session s : held) heldIds.add(s.getId());
        List<AttendanceRecord> records = recordRepository.findByGroupId(groupId).stream().filter(r -> heldIds.contains(r.getSessionId())).toList();
        Set<UUID> studentIds = new LinkedHashSet<>();
        studentIds.addAll(groupAccess.activeStudentIds(groupId, LocalDate.now()));
        for (Session s : held) studentIds.addAll(groupAccess.activeStudentIds(groupId, s.scheduledLocalDate()));
        for (AttendanceRecord r : records) studentIds.add(r.getStudentId());
        Map<UUID, UserSummary> summaries = userDirectory.getSummaries(studentIds);
        List<StudentAttendanceSummary> studentList = new ArrayList<>();
        int recordedSessions = 0;
        for (Session s : held) if (records.stream().anyMatch(r -> r.getSessionId().equals(s.getId()))) recordedSessions++;
        for (UUID sid : studentIds) {
            int sessionsForStudent = 0;
            for (Session s : held) if (groupAccess.wasStudentInGroup(sid, groupId, s.scheduledLocalDate())) sessionsForStudent++;
            List<AttendanceRecord> mine = records.stream().filter(r -> r.getStudentId().equals(sid)).toList();
            int present = 0, late = 0, absent = 0, excused = 0, partial = 0;
            for (AttendanceRecord r : mine) {
                switch (r.getStatus()) {
                    case PRESENT -> present++;
                    case LATE -> late++;
                    case ABSENT -> absent++;
                    case EXCUSED -> excused++;
                    case PARTIAL -> partial++;
                }
            }
            int marked = mine.size();
            int unmarked = Math.max(0, sessionsForStudent - marked);
            int denominator = present + late + absent + partial;
            double rate = denominator == 0 ? 0.0 : Math.round(1000.0 * (present + late + partial * 0.5) / denominator) / 10.0;
            UserSummary sum = summaries.get(sid);
            studentList.add(new StudentAttendanceSummary(sid, sum == null ? null : sum.fullName(), sessionsForStudent, marked, unmarked,
                    present, late, absent, excused, partial, rate));
        }
        List<AbsenceFollowupDto> followups = followupRepository.findByGroupIdOrderByDetectedAtDesc(groupId).stream().map(this::toFollowupDto).toList();
        return new GroupAttendanceDto(groupId, from, to, held.size(), cancelled, recordedSessions, studentList, followups);
    }

    // ---- Export ----
    @Transactional
    public AttendanceExportDto createExport(CurrentUser actor, UUID sessionId) {
        Session session = sessionService.requireSession(sessionId);
        requireCanManage(actor, session);
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Attendance cannot be exported for a cancelled session.");
        }
        SessionAttendanceDto sheet = buildSessionAttendance(actor, session, true);
        GroupInfo group = groupAccess.findInfo(session.getGroupId());
        if (group == null) throw ApiException.notFound("Group");
        List<AttendancePngRenderer.Row> rows = new ArrayList<>();
        for (AttendanceRecordDto r : sheet.records()) {
            String label = statusLabelAr(r.status());
            String name = r.studentName() == null ? "طالب" : r.studentName();
            if ("ABSENT".equals(r.status()) && !properties.getPolicy().isAttendanceImageAllowAbsentNames()) {
                name = "طالب";
            }
            rows.add(new AttendancePngRenderer.Row(name, label, r.note()));
        }
        ZoneId zone = ZoneId.of(session.getTimezone());
        String dateLine = session.getScheduledStartAt().atZone(zone).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " (" + session.getTimezone() + ")";
        String topic = session.getTopic() == null || session.getTopic().isBlank() ? "جلسة" : session.getTopic();
        byte[] png = pngRenderer.render("سجل الحضور — " + group.name(), topic + " • " + group.name(), dateLine, rows,
                "تم الإنشاء بواسطة " + actor.keycloakSubject() + " في " + Instant.now());
        AttendanceExport export = new AttendanceExport();
        export.setSessionId(sessionId);
        export.setGroupId(session.getGroupId());
        export.setFormat("PNG");
        export.setStatus("COMPLETED");
        export.setContentType("image/png");
        export.setSizeBytes((long) png.length);
        export.setRequestedBy(actor.id());
        export.setGeneratedAt(Instant.now());
        export.setId(export.getId());
        String key = "attendance/exports/" + session.getGroupId() + "/" + sessionId + "/" + UUID.randomUUID() + ".png";
        export = exportRepository.save(export);
        export.setObjectKey("attendance/exports/" + session.getGroupId() + "/" + sessionId + "/" + export.getId() + ".png");
        export.setChecksumSha256(sha256(png));
        objectStorage.put(export.getObjectKey(), png, "image/png");
        export = exportRepository.save(export);
        auditService.record(actor.id(), actor.keycloakSubject(), "ATTENDANCE_EXPORTED", "ATTENDANCE_EXPORT", export.getId().toString(), null,
                Map.of("sessionId", sessionId.toString(), "groupId", session.getGroupId().toString(), "bytes", png.length), null);
        return toExportDto(export);
    }

    @Transactional(readOnly = true)
    public AttendanceExportDto getExport(CurrentUser actor, UUID exportId) {
        AttendanceExport export = exportRepository.findById(exportId).orElseThrow(() -> ApiException.notFound("Attendance export"));
        requireCanAccessExport(actor, export);
        return toExportDto(export);
    }

    @Transactional(readOnly = true)
    public AttendanceExportDownloadDto downloadExport(CurrentUser actor, UUID exportId) {
        AttendanceExport export = exportRepository.findById(exportId).orElseThrow(() -> ApiException.notFound("Attendance export"));
        requireCanAccessExport(actor, export);
        if (!"COMPLETED".equals(export.getStatus()) || export.getObjectKey() == null) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The attendance export is not available.");
        }
        long ttl = properties.getSecurity().getDownloadTokenTtlSeconds();
        String filename = "attendance-" + export.getSessionId() + ".png";
        String url = objectStorage.createDownloadUrl(export.getObjectKey(), filename, ttl);
        auditService.record(actor.id(), actor.keycloakSubject(), "ATTENDANCE_EXPORT_DOWNLOAD_LINK_ISSUED", "ATTENDANCE_EXPORT", exportId.toString(), null, null, null);
        return new AttendanceExportDownloadDto(exportId, url, ttl, export.getContentType(), filename);
    }

    private void requireCanAccessExport(CurrentUser actor, AttendanceExport export) {
        Session session = sessionService.requireSession(export.getSessionId());
        boolean allowed = actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, export.getGroupId())
                || groupAccess.canTeachGroup(actor, export.getGroupId()) || export.getRequestedBy().equals(actor.id());
        if (!allowed || !canViewGroupContent(actor, session)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this attendance export.");
        }
    }
    private boolean canViewGroupContent(CurrentUser actor, Session session) {
        return actor.platformAdmin() || groupAccess.canViewGroup(actor, session.getGroupId()) || sessionService.canViewSession(actor, session);
    }

    // ---- Absence follow-ups ----
    @Scheduled(cron = "${app.jobs.absence-detection-cron:0 30 2 * * *}")
    public void scheduledDetection() {
        if (!properties.getJobs().isEnabled()) return;
        try { detectAll(); } catch (Exception e) { log.error("Absence detection job failed", e); }
    }

    @Transactional
    private int detectAll() {
        int created = 0;
        LocalDate today = LocalDate.now();
        for (GroupInfo group : groupAccess.activeGroups()) {
            for (UUID studentId : groupAccess.activeStudentIds(group.id(), today)) {
                created += detectAndCreate(group.id(), studentId, Instant.now());
            }
        }
        return created;
    }

    @Transactional
    public AbsenceScanResultDto scanGroup(CurrentUser actor, UUID groupId) {
        if (!(actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, groupId) || groupAccess.canTeachGroup(actor, groupId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only teachers or coordinators can run absence detection for this group.");
        }
        if (groupAccess.findInfo(groupId) == null) throw ApiException.notFound("Group");
        List<UUID> students = groupAccess.activeStudentIds(groupId, LocalDate.now());
        int created = 0;
        Instant now = Instant.now();
        for (UUID studentId : students) created += detectAndCreate(groupId, studentId, now);
        return new AbsenceScanResultDto(groupId, students.size(), created);
    }

    @Transactional
    public List<AbsenceFollowupDto> listFollowups(CurrentUser actor, UUID groupId, AbsenceFollowupStatus status) {
        if (groupAccess.findInfo(groupId) == null) throw ApiException.notFound("Group");
        if (!(actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, groupId) || groupAccess.canTeachGroup(actor, groupId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only teachers or coordinators can view absence follow-ups.");
        }
        List<AbsenceFollowup> list = status == null ? followupRepository.findByGroupIdOrderByDetectedAtDesc(groupId)
                : followupRepository.findByGroupIdAndStatusOrderByDetectedAtDesc(groupId, status);
        return list.stream().map(this::toFollowupDto).toList();
    }

    @Transactional
    public AbsenceFollowupDto patchFollowup(CurrentUser actor, UUID followupId, PatchAbsenceFollowupRequest req) {
        AbsenceFollowup f = followupRepository.findById(followupId).orElseThrow(() -> ApiException.notFound("Absence follow-up"));
        if (!(actor.platformAdmin() || groupAccess.canCoordinateGroup(actor, f.getGroupId()) || groupAccess.canTeachGroup(actor, f.getGroupId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only teachers or coordinators can update absence follow-ups.");
        }
        if (f.getStatus() == AbsenceFollowupStatus.RESOLVED || f.getStatus() == AbsenceFollowupStatus.DISMISSED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This follow-up is closed and cannot be changed.");
        }
        if (req.status() == AbsenceFollowupStatus.OPEN) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "status must be ACKNOWLEDGED, RESOLVED or DISMISSED.");
        }
        if (req.status() == AbsenceFollowupStatus.ACKNOWLEDGED && f.getStatus() != AbsenceFollowupStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only open follow-ups can be acknowledged.");
        }
        String before = f.getStatus().name();
        f.setStatus(req.status());
        if (req.status() != AbsenceFollowupStatus.ACKNOWLEDGED) {
            f.setHandledBy(actor.id());
            f.setHandledAt(Instant.now());
        } else {
            f.setHandledBy(actor.id());
            f.setHandledAt(Instant.now());
        }
        if (req.resolutionNote() != null) f.setResolutionNote(req.resolutionNote().trim());
        f = followupRepository.save(f);
        auditService.record(actor.id(), actor.keycloakSubject(), "ABSENCE_FOLLOWUP_UPDATED", "ABSENCE_FOLLOWUP", f.getId().toString(),
                Map.of("status", before), Map.of("status", f.getStatus().name()), req.resolutionNote());
        return toFollowupDto(f);
    }

    private int detectAndCreate(UUID groupId, UUID studentId, Instant now) {
        List<Session> sessions = sessionRepository.findNonCancelledByGroup(groupId);
        if (sessions.isEmpty()) return 0;
        Map<UUID, AttendanceRecord> bySession = new HashMap<>();
        for (AttendanceRecord r : recordRepository.findByGroupIdAndStudentIdOrderBySessionIdAsc(groupId, studentId)) bySession.put(r.getSessionId(), r);
        if (bySession.isEmpty()) return 0;
        boolean countExcused = properties.getPolicy().isCountExcusedAbsences();
        // Consecutive absence sequence (sessions ordered most recent first; unmarked sessions are skipped/excluded).
        int consecutive = 0;
        List<Map<String, Object>> consecutiveEvidence = new ArrayList<>();
        String latestAbsentSessionId = null;
        for (Session s : sessions) {
            AttendanceRecord r = bySession.get(s.getId());
            if (r == null) continue; // unmarked excluded
            if (r.getStatus() == AttendanceStatus.ABSENT || (countExcused && r.getStatus() == AttendanceStatus.EXCUSED)) {
                if (latestAbsentSessionId == null) latestAbsentSessionId = s.getId().toString();
                consecutive++;
                consecutiveEvidence.add(evidence(s, r));
            } else if (r.getStatus() == AttendanceStatus.EXCUSED && !countExcused) {
                continue; // excused excluded from counting and does not break the chain
            } else {
                break;
            }
        }
        // Rolling window.
        int windowDays = properties.getPolicy().getRollingAbsenceWindowDays();
        Instant windowStart = now.minus(Duration.ofDays(windowDays));
        int rolling = 0;
        String latestRollingSessionId = null;
        List<Map<String, Object>> rollingEvidence = new ArrayList<>();
        for (Session s : sessions) {
            if (s.getScheduledStartAt().isBefore(windowStart) || s.getScheduledStartAt().isAfter(now)) continue;
            AttendanceRecord r = bySession.get(s.getId());
            if (r == null) continue;
            if (r.getStatus() == AttendanceStatus.ABSENT || (countExcused && r.getStatus() == AttendanceStatus.EXCUSED)) {
                if (latestRollingSessionId == null) latestRollingSessionId = s.getId().toString();
                rolling++;
                rollingEvidence.add(evidence(s, r));
            }
        }
        int created = 0;
        int consecutiveThreshold = properties.getPolicy().getConsecutiveAbsenceThreshold();
        if (consecutive >= consecutiveThreshold && latestAbsentSessionId != null) {
            String dedupeKey = "consecutive:" + studentId + ":" + groupId + ":" + latestAbsentSessionId;
            if (createFollowupIfAbsent(groupId, studentId, AbsenceTriggerType.CONSECUTIVE, consecutiveThreshold, windowDays,
                    consecutive, rolling, consecutiveEvidence, dedupeKey, now)) created++;
        }
        int rollingThreshold = properties.getPolicy().getRollingAbsenceThreshold();
        if (rolling >= rollingThreshold && latestRollingSessionId != null) {
            String dedupeKey = "rolling:" + studentId + ":" + groupId + ":" + latestRollingSessionId + ":" + windowStart.atZone(ZoneId.of("UTC")).toLocalDate();
            if (createFollowupIfAbsent(groupId, studentId, AbsenceTriggerType.ROLLING, rollingThreshold, windowDays,
                    consecutive, rolling, rollingEvidence, dedupeKey, now)) created++;
        }
        return created;
    }

    private Map<String, Object> evidence(Session s, AttendanceRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sessionId", s.getId().toString());
        m.put("scheduledStartAt", s.getScheduledStartAt().toString());
        m.put("status", r.getStatus().name());
        m.put("attendanceRecordId", r.getId().toString());
        return m;
    }

    private boolean createFollowupIfAbsent(UUID groupId, UUID studentId, AbsenceTriggerType trigger, int threshold, int windowDays,
                                           int consecutive, int rolling, List<Map<String, Object>> evidence, String dedupeKey, Instant now) {
        if (followupRepository.existsByDedupeKey(dedupeKey)) return false;
        List<AbsenceFollowupStatus> active = List.of(AbsenceFollowupStatus.OPEN, AbsenceFollowupStatus.ACKNOWLEDGED);
        if (!followupRepository.findByStudentIdAndGroupIdAndStatusIn(studentId, groupId, active).isEmpty()) {
            // Avoid duplicate active cases for the same student; only one open follow-up per student/group at a time.
            return false;
        }
        AbsenceFollowup f = new AbsenceFollowup();
        f.setStudentId(studentId);
        f.setGroupId(groupId);
        f.setTriggerType(trigger);
        f.setStatus(AbsenceFollowupStatus.OPEN);
        f.setThresholdUsed(threshold);
        f.setWindowDays(windowDays);
        f.setConsecutiveAbsences(consecutive);
        f.setRollingAbsences(rolling);
        f.setEvidenceJson(toJson(evidence));
        f.setDedupeKey(dedupeKey);
        f.setDetectedAt(now);
        f.setCreatedBy(null);
        f = followupRepository.save(f);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("followupId", f.getId().toString());
        payload.put("studentId", studentId.toString());
        payload.put("groupId", groupId.toString());
        payload.put("triggerType", trigger.name());
        payload.put("threshold", threshold);
        payload.put("consecutiveAbsences", consecutive);
        payload.put("rollingAbsences", rolling);
        payload.put("windowDays", windowDays);
        outboxService.record("ABSENCE_FOLLOWUP", f.getId().toString(), DomainEventType.ABSENCE_FOLLOWUP_CREATED.name(), payload,
                "absence-followup:" + dedupeKey);
        auditService.record(null, "system", "ABSENCE_FOLLOWUP_CREATED", "ABSENCE_FOLLOWUP", f.getId().toString(), null,
                Map.of("studentId", studentId.toString(), "groupId", groupId.toString(), "triggerType", trigger.name(),
                        "consecutiveAbsences", consecutive, "rollingAbsences", rolling), null);
        return true;
    }

    // ---- DTO helpers ----
    private AttendanceRecordDto toRecordDto(AttendanceRecord r, UserSummary summary) {
        return new AttendanceRecordDto(r.getId(), r.getStudentId(), summary == null ? null : summary.fullName(), r.getStatus().name(),
                r.getNote(), r.getRecordedBy(), r.getRecordedAt(), r.getUpdatedBy(), r.getUpdatedAt());
    }
    private AttendanceExportDto toExportDto(AttendanceExport e) {
        String url = null;
        Long ttl = null;
        if ("COMPLETED".equals(e.getStatus()) && e.getObjectKey() != null) {
            ttl = properties.getSecurity().getDownloadTokenTtlSeconds();
            url = "/api/v1/attendance/exports/" + e.getId() + "/download";
        }
        return new AttendanceExportDto(e.getId(), e.getSessionId(), e.getGroupId(), e.getFormat(), e.getStatus(), e.getContentType(),
                e.getSizeBytes(), e.getChecksumSha256(), e.getRequestedBy(), e.getGeneratedAt(), url, ttl);
    }
    private AbsenceFollowupDto toFollowupDto(AbsenceFollowup f) {
        List<Map<String, Object>> evidence;
        try { evidence = objectMapper.readValue(f.getEvidenceJson(), new TypeReference<List<Map<String, Object>>>() {}); }
        catch (Exception e) { evidence = List.of(); }
        return new AbsenceFollowupDto(f.getId(), f.getStudentId(), f.getGroupId(), f.getTriggerType().name(), f.getStatus().name(),
                f.getThresholdUsed(), f.getWindowDays(), f.getConsecutiveAbsences(), f.getRollingAbsences(), evidence, f.getDedupeKey(),
                f.getDetectedAt(), f.getCreatedBy(), f.getHandledBy(), f.getHandledAt(), f.getResolutionNote(), f.getCreatedAt(), f.getUpdatedAt());
    }
    private String statusLabelAr(String status) {
        return switch (status) {
            case "PRESENT" -> "حاضر";
            case "LATE" -> "متأخر";
            case "ABSENT" -> "غائب";
            case "EXCUSED" -> "معذور";
            case "PARTIAL" -> "جزئي";
            default -> "لم يُسجّل";
        };
    }
    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize evidence", e); }
    }
    private String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
