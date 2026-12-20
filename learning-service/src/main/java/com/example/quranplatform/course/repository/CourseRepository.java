package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseScope;
import com.example.quranplatform.course.entity.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID> {
    List<Course> findByGroupIdOrderByCreatedAtDesc(UUID groupId);
    List<Course> findByGroupIdAndStatusOrderByCreatedAtDesc(UUID groupId, CourseStatus status);
    List<Course> findByScopeTypeAndStatusOrderByCreatedAtDesc(CourseScope scopeType, CourseStatus status);
    List<Course> findByIdInOrderByCreatedAtDesc(Collection<UUID> ids);
}
