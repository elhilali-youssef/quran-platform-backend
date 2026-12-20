package com.example.quranplatform.assignment.repository;

import com.example.quranplatform.assignment.entity.AssignmentSubmission;
import com.example.quranplatform.assignment.entity.AssignmentSubmissionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, UUID> {
    List<AssignmentSubmission> findByAssignmentIdAndStudentIdOrderByAttemptNumberDesc(UUID assignmentId, UUID studentId);
    List<AssignmentSubmission> findByAssignmentIdAndStudentIdAndCurrentTrue(UUID assignmentId, UUID studentId);
    List<AssignmentSubmission> findByAssignmentIdAndCurrentTrueOrderBySubmittedAtDesc(UUID assignmentId);
    List<AssignmentSubmission> findByAssignmentIdOrderBySubmittedAtDesc(UUID assignmentId);
    List<AssignmentSubmission> findByStudentIdOrderBySubmittedAtDesc(UUID studentId);
    long countByAssignmentIdAndStudentId(UUID assignmentId, UUID studentId);
    Optional<AssignmentSubmission> findFirstByAssignmentIdAndStudentIdOrderByAttemptNumberDesc(UUID assignmentId, UUID studentId);
    @Query("""
      select s from AssignmentSubmission s
      where s.groupId in :groupIds and s.current = true and s.status in :statuses
      order by s.submittedAt asc
      """)
    List<AssignmentSubmission> findCurrentByGroupIdsAndStatuses(@Param("groupIds") Collection<UUID> groupIds,
                                                                @Param("statuses") Collection<AssignmentSubmissionStatus> statuses);

    long countByGroupIdAndCurrentTrueAndStatusIn(UUID groupId, Collection<AssignmentSubmissionStatus> statuses);
}
