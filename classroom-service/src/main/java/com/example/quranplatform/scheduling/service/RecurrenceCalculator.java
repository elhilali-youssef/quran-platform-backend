package com.example.quranplatform.scheduling.service;

import com.example.quranplatform.scheduling.entity.GroupSchedule;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** Pure recurrence calculation using local wall-clock time in the schedule's IANA timezone. */
public final class RecurrenceCalculator {
    private RecurrenceCalculator() {}

    public record Occurrence(LocalDate localDate, Instant startAt, Instant endAt, String generationKey) {}

    public static List<Occurrence> occurrences(GroupSchedule schedule, LocalDate windowStart, LocalDate windowEnd) {
        List<Occurrence> result = new ArrayList<>();
        ZoneId zone = ZoneId.of(schedule.getTimezone());
        LocalDate from = schedule.getEffectiveFrom() != null && schedule.getEffectiveFrom().isAfter(windowStart) ? schedule.getEffectiveFrom() : windowStart;
        LocalDate until = schedule.getEffectiveUntil() != null && schedule.getEffectiveUntil().isBefore(windowEnd) ? schedule.getEffectiveUntil() : windowEnd;
        for (LocalDate date = from; !date.isAfter(until); date = date.plusDays(1)) {
            if (!matches(date.getDayOfWeek(), schedule.getDayOfWeek())) continue;
            ZonedDateTime start = ZonedDateTime.of(date, schedule.getStartTime(), zone);
            ZonedDateTime end = ZonedDateTime.of(date, schedule.getEndTime(), zone);
            Instant startAt = start.toInstant();
            Instant endAt = end.toInstant();
            if (!endAt.isAfter(startAt)) endAt = end.toInstant().plusSeconds(24 * 3600);
            String key = schedule.getId() + ":" + date + ":" + schedule.getStartTime();
            result.add(new Occurrence(date, startAt, endAt, key));
        }
        return result;
    }

    private static boolean matches(DayOfWeek actual, DayOfWeek desired) {
        return actual == desired;
    }
}
