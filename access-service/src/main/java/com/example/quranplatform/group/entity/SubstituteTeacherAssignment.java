package com.example.quranplatform.group.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "substitute_teacher_assignments")
@Getter @Setter @NoArgsConstructor
public class SubstituteTeacherAssignment extends BaseEntity {
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private LocalDate validFrom;
    @Column(nullable = false)
    private LocalDate validUntil;
    private UUID createdBy;

    public boolean covers(LocalDate date) {
        return !date.isBefore(validFrom) && !date.isAfter(validUntil);
    }
}
