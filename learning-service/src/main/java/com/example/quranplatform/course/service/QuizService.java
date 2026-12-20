package com.example.quranplatform.course.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.AttemptDto;
import com.example.quranplatform.course.dto.QuizDto;
import com.example.quranplatform.course.dto.ReviewAttemptRequest;
import com.example.quranplatform.course.dto.SaveQuizRequest;
import com.example.quranplatform.course.dto.SubmitAttemptRequest;

import java.util.List;
import java.util.UUID;

public interface QuizService {
    QuizDto saveQuiz(CurrentUser actor, UUID lessonId, SaveQuizRequest req);
    QuizDto getQuiz(CurrentUser actor, UUID lessonId);
    AttemptDto submitAttempt(CurrentUser actor, UUID lessonId, SubmitAttemptRequest req);
    List<AttemptDto> listAttempts(CurrentUser actor, UUID lessonId);
    AttemptDto getAttempt(CurrentUser actor, UUID attemptId);
    AttemptDto reviewAttempt(CurrentUser actor, UUID attemptId, ReviewAttemptRequest req);
}
