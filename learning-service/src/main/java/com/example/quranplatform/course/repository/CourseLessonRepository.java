package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.CourseLesson;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CourseLessonRepository extends JpaRepository<CourseLesson, UUID> {
    List<CourseLesson> findByCourseModuleIdOrderByOrderIndexAsc(UUID courseModuleId);
    List<CourseLesson> findByCourseId(UUID courseId);
    List<CourseLesson> findByCourseIdIn(Collection<UUID> courseIds);
}
