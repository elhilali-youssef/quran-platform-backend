package com.example.quranplatform.scheduling;

import com.example.quranplatform.scheduling.entity.GroupSchedule;
import com.example.quranplatform.scheduling.service.RecurrenceCalculator;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RecurrenceCalculatorTest {

    @Test
    void occurrencesUseLocalWallClockAcrossDstBoundary() {
        GroupSchedule schedule = new GroupSchedule();
        schedule.setId(UUID.randomUUID());
        schedule.setTimezone("Europe/Paris");
        schedule.setDayOfWeek(DayOfWeek.SUNDAY);
        schedule.setStartTime(LocalTime.of(10, 0));
        schedule.setEndTime(LocalTime.of(11, 30));
        schedule.setEffectiveFrom(LocalDate.of(2026, 3, 22));
        schedule.setEffectiveUntil(LocalDate.of(2026, 4, 5));

        var occurrences = RecurrenceCalculator.occurrences(schedule, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 30));

        assertThat(occurrences).hasSize(3);
        // 2026-03-29 is the EU DST switch day: local 10:00 stays 10:00 (08:00Z instead of 09:00Z).
        assertThat(occurrences.get(0).localDate()).isEqualTo(LocalDate.of(2026, 3, 22));
        assertThat(occurrences.get(0).startAt()).isEqualTo(Instant.parse("2026-03-22T09:00:00Z"));
        assertThat(occurrences.get(1).localDate()).isEqualTo(LocalDate.of(2026, 3, 29));
        assertThat(occurrences.get(1).startAt()).isEqualTo(Instant.parse("2026-03-29T08:00:00Z"));
        assertThat(occurrences.get(1).endAt().atZone(ZoneId.of("Europe/Paris")).toLocalTime()).isEqualTo(LocalTime.of(11, 30));
        assertThat(occurrences).extracting(RecurrenceCalculator.Occurrence::generationKey).doesNotHaveDuplicates();
    }

    @Test
    void occurrencesRespectEffectiveRangeAndReturnEmptyWhenOutsideWindow() {
        GroupSchedule schedule = new GroupSchedule();
        schedule.setId(UUID.randomUUID());
        schedule.setTimezone("Africa/Casablanca");
        schedule.setDayOfWeek(DayOfWeek.MONDAY);
        schedule.setStartTime(LocalTime.of(18, 0));
        schedule.setEndTime(LocalTime.of(19, 0));
        schedule.setEffectiveFrom(LocalDate.of(2026, 1, 12));
        schedule.setEffectiveUntil(LocalDate.of(2026, 1, 26));

        var occurrences = RecurrenceCalculator.occurrences(schedule, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28));
        assertThat(occurrences).extracting(RecurrenceCalculator.Occurrence::localDate)
                .containsExactly(LocalDate.of(2026, 1, 12), LocalDate.of(2026, 1, 19), LocalDate.of(2026, 1, 26));
        assertThat(RecurrenceCalculator.occurrences(schedule, LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))).isEmpty();
    }
}
