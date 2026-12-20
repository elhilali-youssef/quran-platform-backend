package com.example.quranplatform.verse.repository;

import com.example.quranplatform.verse.entity.VerseActivityStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VerseActivityStatusHistoryRepository extends JpaRepository<VerseActivityStatusHistory, UUID> {
    List<VerseActivityStatusHistory> findByActivityIdOrderByCreatedAtAsc(UUID activityId);
}
