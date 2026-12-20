package com.example.quranplatform.scheduling.mapper;

import com.example.quranplatform.scheduling.dto.ScheduleDto;
import com.example.quranplatform.scheduling.entity.GroupSchedule;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.time.DayOfWeek;
import java.time.LocalTime;

@Mapper(componentModel = "spring")
public interface ScheduleMapper {
    @Mapping(target = "dayOfWeek", source = "dayOfWeek", qualifiedByName = "dayOfWeekToString")
    @Mapping(target = "startTime", source = "startTime", qualifiedByName = "localTimeToString")
    @Mapping(target = "endTime", source = "endTime", qualifiedByName = "localTimeToString")
    ScheduleDto toDto(GroupSchedule schedule);

    @Named("dayOfWeekToString")
    default String dayOfWeekToString(DayOfWeek dayOfWeek) {
        return dayOfWeek == null ? null : dayOfWeek.name();
    }

    @Named("localTimeToString")
    default String localTimeToString(LocalTime time) {
        return time == null ? null : time.toString();
    }
}
