package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.LessonBookmark;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LessonBookmarkRepository extends JpaRepository<LessonBookmark, UUID> {
    List<LessonBookmark> findByUserIdAndLessonIdOrderByCreatedAtDesc(UUID userId, UUID lessonId);
}
