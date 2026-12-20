package com.example.quranplatform.scheduling.repository;

import com.example.quranplatform.scheduling.entity.GroupSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface GroupScheduleRepository extends JpaRepository<GroupSchedule, UUID> {
    List<GroupSchedule> findByGroupIdOrderByDayOfWeekAscStartTimeAsc(UUID groupId);
    boolean existsByGroupIdAndDayOfWeekAndStartTimeAndEffectiveFrom(UUID groupId, java.time.DayOfWeek dayOfWeek, java.time.LocalTime startTime, LocalDate effectiveFrom);

    @Query("""
      select s from GroupSchedule s
      where s.active = true and (s.effectiveFrom is null or s.effectiveFrom <= :until)
        and (s.effectiveUntil is null or s.effectiveUntil >= :from)
      """)
    List<GroupSchedule> findActiveForGeneration(@Param("from") LocalDate from, @Param("until") LocalDate until);
}
