package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.QuizQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestion, UUID> {
    List<QuizQuestion> findByQuizIdOrderByOrderIndexAsc(UUID quizId);
    void deleteByQuizId(UUID quizId);
}
