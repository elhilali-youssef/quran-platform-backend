package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {
    List<QuizAttempt> findByQuizIdOrderBySubmittedAtDesc(UUID quizId);
    List<QuizAttempt> findByLessonIdAndStudentIdOrderBySubmittedAtDesc(UUID lessonId, UUID studentId);
    List<QuizAttempt> findByStudentIdAndCourseId(UUID studentId, UUID courseId);
    List<QuizAttempt> findByCourseId(UUID courseId);
}
