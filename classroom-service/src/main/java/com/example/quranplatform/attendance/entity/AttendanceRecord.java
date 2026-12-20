package com.example.quranplatform.attendance.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_records", uniqueConstraints = {
        @UniqueConstraint(name = "uq_attendance_session_student", columnNames = {"session_id", "student_id"})
}, indexes = {
        @Index(name = "idx_attendance_session_status", columnList = "session_id, status"),
        @Index(name = "idx_attendance_student_session", columnList = "student_id, session_id"),
        @Index(name = "idx_attendance_group", columnList = "group_id")
})
@Getter @Setter @NoArgsConstructor
public class AttendanceRecord extends BaseEntity {
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID studentId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttendanceStatus status;
    @Column(length = 1000)
    private String note;
    @Column(nullable = false)
    private UUID recordedBy;
    @Column(nullable = false)
    private Instant recordedAt = Instant.now();
    private UUID updatedBy;
}
