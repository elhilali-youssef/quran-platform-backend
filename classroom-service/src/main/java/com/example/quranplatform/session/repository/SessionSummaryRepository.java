package com.example.quranplatform.session.repository;

import com.example.quranplatform.session.entity.SessionSummary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SessionSummaryRepository extends JpaRepository<SessionSummary, UUID> {
    Optional<SessionSummary> findBySessionId(UUID sessionId);
}
