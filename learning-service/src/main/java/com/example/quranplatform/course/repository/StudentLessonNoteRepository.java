package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.StudentLessonNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StudentLessonNoteRepository extends JpaRepository<StudentLessonNote, UUID> {
    List<StudentLessonNote> findByUserIdAndLessonIdOrderByCreatedAtDesc(UUID userId, UUID lessonId);
}
