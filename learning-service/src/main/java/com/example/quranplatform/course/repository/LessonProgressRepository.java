package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.LessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, UUID> {
    Optional<LessonProgress> findByUserIdAndLessonId(UUID userId, UUID lessonId);
    List<LessonProgress> findByUserIdAndCourseId(UUID userId, UUID courseId);
    List<LessonProgress> findByLessonIdIn(Collection<UUID> lessonIds);
    List<LessonProgress> findByCourseId(UUID courseId);
}
