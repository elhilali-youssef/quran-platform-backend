package com.example.quranplatform.identity.entity;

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
@Table(name = "app_user")
@Getter @Setter @NoArgsConstructor
public class AppUser extends BaseEntity {
    @Column(name = "keycloak_subject", unique = true, nullable = false, updatable = false, length = 255)
    private String keycloakSubject;

    @Column(unique = true, length = 320)
    private String email;

    @Column(length = 40)
    private String phone;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(name = "preferred_language", nullable = false, length = 10)
    private String preferredLanguage = "ar";

    @Column(nullable = false, length = 64)
    private String timezone = "UTC";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;
}
