package com.example.quranplatform.identity.repository;

import com.example.quranplatform.identity.entity.AppUser;
import com.example.quranplatform.identity.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByKeycloakSubject(String keycloakSubject);
    Optional<AppUser> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    long countByStatus(UserStatus status);

    @Query("""
        select u from AppUser u
        where (:q is null or lower(u.fullName) like lower(concat('%', cast(:q as string), '%'))
               or lower(coalesce(u.email, '')) like lower(concat('%', cast(:q as string), '%')))
          and (:status is null or u.status = :status)
        """)
    Page<AppUser> search(@Param("q") String q, @Param("status") UserStatus status, Pageable pageable);
}
