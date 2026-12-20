package com.example.quranplatform.recitation.repository;

import com.example.quranplatform.recitation.entity.RecitationSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RecitationSubmissionRepository extends JpaRepository<RecitationSubmission, UUID> {
    List<RecitationSubmission> findByAssignmentIdAndStudentIdOrderByCreatedAtDesc(UUID assignmentId, UUID studentId);
    Optional<RecitationSubmission> findBySubmissionId(UUID submissionId);
    List<RecitationSubmission> findByAssignmentIdOrderByCreatedAtDesc(UUID assignmentId);
    List<RecitationSubmission> findByStudentIdOrderByCreatedAtDesc(UUID studentId);
}
