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

@Entity
@Table(name = "groups")
@Getter @Setter @NoArgsConstructor
public class Group extends BaseEntity {
    @Column(nullable = false, length = 200)
    private String name;
    @Column(unique = true, length = 60)
    private String code;
    @Column(length = 2000)
    private String description;
    @Column(nullable = false, length = 64)
    private String timezone = "Africa/Casablanca";
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GroupStatus status = GroupStatus.ACTIVE;
}
