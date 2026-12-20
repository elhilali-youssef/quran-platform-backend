package com.example.quranplatform.verse.repository;

import com.example.quranplatform.verse.entity.VerseActivity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VerseActivityRepository extends JpaRepository<VerseActivity, UUID> {
    List<VerseActivity> findBySessionIdOrderByPresentedOrderAscCreatedAtAsc(UUID sessionId);
    Optional<VerseActivity> findBySessionIdAndStudentId(UUID sessionId, UUID studentId);
    List<VerseActivity> findByStudentIdOrderByCreatedAtDesc(UUID studentId);
    long countBySessionId(UUID sessionId);
}
