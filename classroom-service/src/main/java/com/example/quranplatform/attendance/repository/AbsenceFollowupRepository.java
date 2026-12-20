package com.example.quranplatform.attendance.repository;

import com.example.quranplatform.attendance.entity.AbsenceFollowup;
import com.example.quranplatform.attendance.entity.AbsenceFollowupStatus;
import com.example.quranplatform.attendance.entity.AbsenceTriggerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AbsenceFollowupRepository extends JpaRepository<AbsenceFollowup, UUID> {
    List<AbsenceFollowup> findByGroupIdOrderByDetectedAtDesc(UUID groupId);
    List<AbsenceFollowup> findByGroupIdAndStatusOrderByDetectedAtDesc(UUID groupId, AbsenceFollowupStatus status);
    List<AbsenceFollowup> findByStudentIdOrderByDetectedAtDesc(UUID studentId);
    List<AbsenceFollowup> findByStudentIdAndGroupIdAndStatusIn(UUID studentId, UUID groupId, List<AbsenceFollowupStatus> statuses);
    Optional<AbsenceFollowup> findByDedupeKey(String dedupeKey);
    boolean existsByDedupeKey(String dedupeKey);
    List<AbsenceFollowup> findByGroupIdAndTriggerTypeAndStatusIn(UUID groupId, AbsenceTriggerType triggerType, List<AbsenceFollowupStatus> statuses);
    List<AbsenceFollowup> findByGroupIdAndStatusInOrderByDetectedAtDesc(UUID groupId, Collection<AbsenceFollowupStatus> statuses);
    List<AbsenceFollowup> findByGroupIdInAndStatusInOrderByDetectedAtDesc(Collection<UUID> groupIds, Collection<AbsenceFollowupStatus> statuses);
    List<AbsenceFollowup> findByGroupIdInOrderByDetectedAtDesc(Collection<UUID> groupIds);
    long countByGroupIdAndStatusIn(UUID groupId, Collection<AbsenceFollowupStatus> statuses);
}
