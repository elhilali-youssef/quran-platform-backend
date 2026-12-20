package com.example.quranplatform.group.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "group_memberships")
@Getter @Setter @NoArgsConstructor
public class GroupMembership extends BaseEntity {
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipRole role;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipStatus status = MembershipStatus.ACTIVE;
    @Column(nullable = false)
    private LocalDate validFrom = LocalDate.now();
    private LocalDate validUntil;
    private UUID createdBy;

    public boolean coversDate(LocalDate date) {
        if (status == MembershipStatus.ENDED && validUntil != null && date.isAfter(validUntil)) return false;
        return !date.isBefore(validFrom) && (validUntil == null || !date.isAfter(validUntil));
    }
}
