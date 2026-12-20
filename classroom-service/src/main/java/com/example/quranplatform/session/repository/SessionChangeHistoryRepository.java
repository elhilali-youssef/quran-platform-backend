package com.example.quranplatform.session.repository;

import com.example.quranplatform.session.entity.SessionChangeHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SessionChangeHistoryRepository extends JpaRepository<SessionChangeHistory, UUID> {
    List<SessionChangeHistory> findBySessionIdOrderByCreatedAtDesc(UUID sessionId);
}
