package com.example.quranplatform.attendance.repository;

import com.example.quranplatform.attendance.entity.AttendanceExport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AttendanceExportRepository extends JpaRepository<AttendanceExport, UUID> {
    List<AttendanceExport> findBySessionIdOrderByCreatedAtDesc(UUID sessionId);
    List<AttendanceExport> findByGroupIdOrderByGeneratedAtDesc(UUID groupId);
    List<AttendanceExport> findByGroupIdInOrderByGeneratedAtDesc(Collection<UUID> groupIds);
}
