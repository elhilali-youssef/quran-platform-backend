package com.example.quranplatform.scheduling.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.group.entity.GroupStatus;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.scheduling.dto.CreateScheduleRequest;
import com.example.quranplatform.scheduling.dto.PatchScheduleRequest;
import com.example.quranplatform.scheduling.dto.ScheduleDto;
import com.example.quranplatform.scheduling.entity.GroupSchedule;
import com.example.quranplatform.scheduling.mapper.ScheduleMapper;
import com.example.quranplatform.scheduling.repository.GroupScheduleRepository;
import com.example.quranplatform.scheduling.service.RecurrenceCalculator;
import com.example.quranplatform.scheduling.service.ScheduleService;
import com.example.quranplatform.session.service.MeetingProvider;
import com.example.quranplatform.session.service.SessionService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ScheduleServiceImpl implements ScheduleService {
    private static final Logger log = LoggerFactory.getLogger(ScheduleServiceImpl.class);
    private final GroupScheduleRepository repository;
    private final AccessInternalClient access;
    private final SessionService sessionService;
    private final MeetingProvider meetingProvider;
    private final AuditService auditService;
    private final AppProperties properties;
    private final ScheduleMapper scheduleMapper;

    @Transactional(readOnly = true)
    public List<ScheduleDto> list(CurrentUser actor, UUID groupId) {
        access.requireCanViewGroup(actor, groupId);
        return repository.findByGroupIdOrderByDayOfWeekAscStartTimeAsc(groupId).stream().map(scheduleMapper::toDto).toList();
    }

    @Transactional
    public ScheduleDto create(CurrentUser actor, UUID groupId, CreateScheduleRequest req) {
        access.requireCanTeachGroup(actor, groupId);
        var groupInfo = access.requireActiveGroup(groupId);
        validateTimes(req.startTime(), req.endTime());
        String tz = validateTimezone(req.timezone() == null || req.timezone().isBlank() ? groupInfo.timezone() : req.timezone());
        LocalDate from = req.effectiveFrom() == null ? LocalDate.now() : req.effectiveFrom();
        if (req.effectiveUntil() != null && req.effectiveUntil().isBefore(from)) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "effectiveUntil must not be before effectiveFrom.");
        }
        if (repository.existsByGroupIdAndDayOfWeekAndStartTimeAndEffectiveFrom(groupId, req.dayOfWeek(), req.startTime(), from)) {
            throw ApiException.conflict(ErrorCodes.CONFLICT, "An identical schedule already exists.");
        }
        GroupSchedule s = new GroupSchedule();
        s.setGroupId(groupId);
        s.setDayOfWeek(req.dayOfWeek());
        s.setStartTime(req.startTime());
        s.setEndTime(req.endTime());
        s.setTimezone(tz);
        s.setMeetUrl(meetingProvider.validateAndNormalizeUrl(req.meetUrl()));
        s.setEffectiveFrom(from);
        s.setEffectiveUntil(req.effectiveUntil());
        s.setActive(true);
        s.setDefaultTopic(req.defaultTopic());
        s.setCreatedBy(actor.id());
        GroupSchedule saved = repository.save(s);
        generateForSchedule(saved, LocalDate.now());
        auditService.record(actor.id(), actor.keycloakSubject(), "SCHEDULE_CREATED", "GROUP_SCHEDULE", saved.getId().toString(), null, scheduleMapper.toDto(saved), null);
        return scheduleMapper.toDto(saved);
    }

    @Transactional
    public ScheduleDto patch(CurrentUser actor, UUID scheduleId, PatchScheduleRequest req) {
        GroupSchedule s = repository.findById(scheduleId).orElseThrow(() -> ApiException.notFound("Schedule"));
        access.requireCanTeachGroup(actor, s.getGroupId());
        ScheduleDto before = scheduleMapper.toDto(s);
        if (req.dayOfWeek() != null) s.setDayOfWeek(req.dayOfWeek());
        if (req.startTime() != null) s.setStartTime(req.startTime());
        if (req.endTime() != null) s.setEndTime(req.endTime());
        validateTimes(s.getStartTime(), s.getEndTime());
        if (req.timezone() != null && !req.timezone().isBlank()) s.setTimezone(validateTimezone(req.timezone()));
        if (req.meetUrl() != null) s.setMeetUrl(meetingProvider.validateAndNormalizeUrl(req.meetUrl()));
        if (req.effectiveFrom() != null) s.setEffectiveFrom(req.effectiveFrom());
        if (req.effectiveUntil() != null) s.setEffectiveUntil(req.effectiveUntil());
        if (s.getEffectiveFrom() != null && s.getEffectiveUntil() != null && s.getEffectiveUntil().isBefore(s.getEffectiveFrom())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "effectiveUntil must not be before effectiveFrom.");
        }
        if (req.active() != null) s.setActive(req.active());
        if (req.defaultTopic() != null) s.setDefaultTopic(req.defaultTopic());
        boolean identityChanged = req.dayOfWeek() != null || req.startTime() != null || req.effectiveFrom() != null;
        if (identityChanged && s.getEffectiveFrom() != null && repository.existsByGroupIdAndDayOfWeekAndStartTimeAndEffectiveFrom(s.getGroupId(), s.getDayOfWeek(), s.getStartTime(), s.getEffectiveFrom())) {
            // Check whether it is this row itself
            boolean same = Objects.equals(before.dayOfWeek(), s.getDayOfWeek().name()) && Objects.equals(before.startTime(), s.getStartTime().toString()) && Objects.equals(before.effectiveFrom(), s.getEffectiveFrom());
            if (!same) throw ApiException.conflict(ErrorCodes.CONFLICT, "An identical schedule already exists.");
        }
        GroupSchedule saved = repository.save(s);
        if (saved.isActive()) generateForSchedule(saved, LocalDate.now());
        auditService.record(actor.id(), actor.keycloakSubject(), "SCHEDULE_UPDATED", "GROUP_SCHEDULE", saved.getId().toString(), before, scheduleMapper.toDto(saved), null);
        return scheduleMapper.toDto(saved);
    }

    @Transactional
    private void generateForSchedule(GroupSchedule schedule, LocalDate today) {
        if (!schedule.isActive()) return;
        var groupInfo = access.findInfo(schedule.getGroupId());
        if (groupInfo == null || groupInfo.status() != GroupStatus.ACTIVE) return;
        LocalDate horizonEnd = today.plusWeeks(properties.getJobs().getScheduleGenerationHorizonWeeks());
        for (RecurrenceCalculator.Occurrence occ : RecurrenceCalculator.occurrences(schedule, today, horizonEnd)) {
            sessionService.createGeneratedOccurrence(schedule.getGroupId(), schedule.getId(), occ.startAt(), occ.endAt(),
                    schedule.getTimezone(), schedule.getDefaultTopic(), schedule.getMeetUrl(), occ.generationKey(), schedule.getCreatedBy());
        }
    }

    @Scheduled(cron = "${app.jobs.session-generation-cron:0 0 1 * * *}")
    public void scheduledGeneration() {
        if (!properties.getJobs().isEnabled()) return;
        generateFutureSessions();
    }

    @Transactional
    public int generateFutureSessions() {
        LocalDate today = LocalDate.now();
        LocalDate horizonEnd = today.plusWeeks(properties.getJobs().getScheduleGenerationHorizonWeeks());
        int count = 0;
        for (GroupSchedule schedule : repository.findActiveForGeneration(today, horizonEnd)) {
            var info = access.findInfo(schedule.getGroupId());
            if (info == null || info.status() != GroupStatus.ACTIVE) continue;
            for (RecurrenceCalculator.Occurrence occ : RecurrenceCalculator.occurrences(schedule, today, horizonEnd)) {
                sessionService.createGeneratedOccurrence(schedule.getGroupId(), schedule.getId(), occ.startAt(), occ.endAt(),
                        schedule.getTimezone(), schedule.getDefaultTopic(), schedule.getMeetUrl(), occ.generationKey(), schedule.getCreatedBy());
                count++;
            }
        }
        log.info("Session generation completed; evaluated {} occurrences", count);
        return count;
    }

    private void validateTimes(LocalTime start, LocalTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "endTime must be after startTime.");
        }
    }

    private String validateTimezone(String timezone) {
        try { return ZoneId.of(timezone).getId(); }
        catch (Exception e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Invalid IANA timezone."); }
    }
}
