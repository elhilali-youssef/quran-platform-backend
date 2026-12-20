package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.CourseGroupAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseGroupAssignmentRepository extends JpaRepository<CourseGroupAssignment, UUID> {
    List<CourseGroupAssignment> findByGroupId(UUID groupId);
    List<CourseGroupAssignment> findByGroupIdIn(Collection<UUID> groupIds);
    List<CourseGroupAssignment> findByCourseId(UUID courseId);
    List<CourseGroupAssignment> findByCourseIdAndGroupId(UUID courseId, UUID groupId);
    List<CourseGroupAssignment> findByCourseIdAndGroupIdIn(UUID courseId, Collection<UUID> groupIds);
    Optional<CourseGroupAssignment> findByCourseVersionIdAndGroupId(UUID courseVersionId, UUID groupId);
    boolean existsByCourseVersionIdAndGroupId(UUID courseVersionId, UUID groupId);
    boolean existsByCourseIdAndGroupId(UUID courseId, UUID groupId);
}
