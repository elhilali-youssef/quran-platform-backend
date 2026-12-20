package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.QuizAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface QuizAnswerRepository extends JpaRepository<QuizAnswer, UUID> {
    List<QuizAnswer> findByAttemptIdOrderByCreatedAtAsc(UUID attemptId);
}
