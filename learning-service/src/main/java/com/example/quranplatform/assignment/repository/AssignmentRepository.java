package com.example.quranplatform.assignment.repository;

import com.example.quranplatform.assignment.entity.Assignment;
import com.example.quranplatform.assignment.entity.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {
    List<Assignment> findByGroupIdInAndStatusOrderByDueAtAscCreatedAtDesc(Collection<UUID> groupIds, AssignmentStatus status);
    List<Assignment> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
    List<Assignment> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
    List<Assignment> findByDueAtIsNotNullAndStatus(AssignmentStatus status);
    List<Assignment> findByStatusAndDueAtBetweenOrderByDueAtAsc(AssignmentStatus status, java.time.Instant from, java.time.Instant to);
    List<Assignment> findByCourseLessonId(UUID courseLessonId);
    List<Assignment> findByGroupIdIn(Collection<UUID> groupIds);
}
