package com.example.quranplatform.recitation.repository;

import com.example.quranplatform.recitation.entity.CorrectionStatus;
import com.example.quranplatform.recitation.entity.RecitationCorrection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface RecitationCorrectionRepository extends JpaRepository<RecitationCorrection, UUID> {
    List<RecitationCorrection> findByStudentIdOrderByCreatedAtDesc(UUID studentId);
    List<RecitationCorrection> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
    List<RecitationCorrection> findByStudentIdAndGroupIdOrderByCreatedAtDesc(UUID studentId, UUID groupId);
    List<RecitationCorrection> findByGroupIdInAndStatusInOrderByCreatedAtDesc(Collection<UUID> groupIds, Collection<CorrectionStatus> statuses);
    List<RecitationCorrection> findByGroupIdInOrderByCreatedAtDesc(Collection<UUID> groupIds);
}
