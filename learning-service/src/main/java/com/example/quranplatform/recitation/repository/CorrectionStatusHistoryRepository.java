package com.example.quranplatform.recitation.repository;

import com.example.quranplatform.recitation.entity.CorrectionStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CorrectionStatusHistoryRepository extends JpaRepository<CorrectionStatusHistory, UUID> {
    List<CorrectionStatusHistory> findByCorrectionIdOrderByCreatedAtAsc(UUID correctionId);
}
