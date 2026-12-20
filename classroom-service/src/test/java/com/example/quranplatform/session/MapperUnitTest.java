package com.example.quranplatform.session;

import com.example.quranplatform.scheduling.entity.GroupSchedule;
import com.example.quranplatform.scheduling.mapper.ScheduleMapper;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import com.example.quranplatform.session.mapper.SessionMapper;
import com.example.quranplatform.verse.entity.VerseActivityStatusHistory;
import com.example.quranplatform.verse.mapper.VerseActivityMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MapperUnitTest {

    @Test
    void classroomMappersConvertEnumsAndValueObjects() {
        UUID id = UUID.randomUUID();

        GroupSchedule schedule = new GroupSchedule();
        schedule.setId(id);
        schedule.setDayOfWeek(DayOfWeek.WEDNESDAY);
        schedule.setStartTime(LocalTime.of(18, 30));
        schedule.setEndTime(LocalTime.of(20, 0));
        schedule.setActive(true);
        var scheduleDto = Mappers.getMapper(ScheduleMapper.class).toDto(schedule);
        assertThat(scheduleDto.dayOfWeek()).isEqualTo("WEDNESDAY");
        assertThat(scheduleDto.startTime()).isEqualTo("18:30");
        assertThat(scheduleDto.endTime()).isEqualTo("20:00");
        assertThat(scheduleDto.active()).isTrue();

        Session session = new Session();
        session.setId(id);
        session.setStatus(SessionStatus.PUBLISHED);
        session.setVerseActivityEnabled(true);
        var sessionDto = Mappers.getMapper(SessionMapper.class).toDto(session);
        assertThat(sessionDto.id()).isEqualTo(id);
        assertThat(sessionDto.status()).isEqualTo("PUBLISHED");
        assertThat(sessionDto.verseActivityEnabled()).isTrue();

        VerseActivityStatusHistory history = new VerseActivityStatusHistory();
        history.setId(id);
        history.setFromStatus("DRAFT");
        history.setToStatus("OPEN");
        var historyDto = Mappers.getMapper(VerseActivityMapper.class).toHistoryDto(history);
        assertThat(historyDto.id()).isEqualTo(id);
        assertThat(historyDto.toStatus()).isEqualTo("OPEN");
    }
}
