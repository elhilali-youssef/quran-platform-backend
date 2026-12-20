package com.example.quranplatform.notification.repository;

import com.example.quranplatform.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    Optional<Notification> findByIdempotencyKey(String idempotencyKey);

    @Query("""
      select n from Notification n
      where n.userId = :userId and n.inAppVisible = true
        and (:unreadOnly = false or n.readAt is null)
      """)
    Page<Notification> findInbox(@Param("userId") UUID userId, @Param("unreadOnly") boolean unreadOnly, Pageable pageable);

    long countByUserIdAndInAppVisibleTrueAndReadAtIsNull(UUID userId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.userId = :userId and n.readAt is null and n.inAppVisible = true")
    int markAllRead(@Param("userId") UUID userId, @Param("now") Instant now);

    long countByUserId(UUID userId);
}
