package com.example.quranplatform.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

public record CreateScheduleRequest(@NotNull DayOfWeek dayOfWeek, @NotNull LocalTime startTime, @NotNull LocalTime endTime,
                                    @Size(max = 64) String timezone, @Size(max = 500) String meetUrl,
                                    LocalDate effectiveFrom, LocalDate effectiveUntil, @Size(max = 300) String defaultTopic) {}
