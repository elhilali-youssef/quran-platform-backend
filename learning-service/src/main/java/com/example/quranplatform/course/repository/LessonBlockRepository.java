package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.LessonBlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface LessonBlockRepository extends JpaRepository<LessonBlock, UUID> {
    List<LessonBlock> findByLessonIdOrderByOrderIndexAsc(UUID lessonId);
    List<LessonBlock> findByLessonIdInOrderByOrderIndexAsc(Collection<UUID> lessonIds);
    void deleteByLessonId(UUID lessonId);
}
