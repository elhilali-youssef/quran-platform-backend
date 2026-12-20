package com.example.quranplatform.session.repository;

import com.example.quranplatform.session.entity.SessionQuranReference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SessionQuranReferenceRepository extends JpaRepository<SessionQuranReference, UUID> {
    List<SessionQuranReference> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
    void deleteBySessionId(UUID sessionId);
}
