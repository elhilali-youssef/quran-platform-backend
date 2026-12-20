package com.example.quranplatform.attendance.repository;

import com.example.quranplatform.attendance.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {
    List<AttendanceRecord> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
    Optional<AttendanceRecord> findBySessionIdAndStudentId(UUID sessionId, UUID studentId);
    List<AttendanceRecord> findByGroupIdAndStudentIdOrderBySessionIdAsc(UUID groupId, UUID studentId);
    List<AttendanceRecord> findByStudentIdOrderBySessionIdAsc(UUID studentId);
    List<AttendanceRecord> findBySessionIdIn(Collection<UUID> sessionIds);

    @Query("select r from AttendanceRecord r where r.groupId = :groupId order by r.sessionId asc")
    List<AttendanceRecord> findByGroupId(@Param("groupId") UUID groupId);
}
