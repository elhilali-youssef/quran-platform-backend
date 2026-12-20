package com.example.quranplatform.course.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.AnswerDto;
import com.example.quranplatform.course.dto.AnswerInput;
import com.example.quranplatform.course.dto.AnswerReview;
import com.example.quranplatform.course.dto.AttemptDto;
import com.example.quranplatform.course.dto.QuestionDto;
import com.example.quranplatform.course.dto.QuestionInput;
import com.example.quranplatform.course.dto.QuizDto;
import com.example.quranplatform.course.dto.ReviewAttemptRequest;
import com.example.quranplatform.course.dto.SaveQuizRequest;
import com.example.quranplatform.course.dto.SubmitAttemptRequest;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.Quiz;
import com.example.quranplatform.course.entity.QuizAnswer;
import com.example.quranplatform.course.entity.QuizAttempt;
import com.example.quranplatform.course.entity.QuizAttemptStatus;
import com.example.quranplatform.course.entity.QuizQuestion;
import com.example.quranplatform.course.entity.QuizQuestionType;
import com.example.quranplatform.course.repository.QuizAnswerRepository;
import com.example.quranplatform.course.repository.QuizAttemptRepository;
import com.example.quranplatform.course.repository.QuizQuestionRepository;
import com.example.quranplatform.course.repository.QuizRepository;
import com.example.quranplatform.course.service.CourseAccessService;
import com.example.quranplatform.course.service.QuizService;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuizServiceImpl implements QuizService {
    private final CourseAccessService access;
    private final QuizRepository quizRepository;
    private final QuizQuestionRepository questionRepository;
    private final QuizAttemptRepository attemptRepository;
    private final QuizAnswerRepository answerRepository;
    private final AccessInternalClient groupAccess;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    // ---- Authoring ----
    @Transactional
    public QuizDto saveQuiz(CurrentUser actor, UUID lessonId, SaveQuizRequest req) {
        CourseLesson lesson = access.requireCanEditLesson(actor, lessonId);
        int passing = req.passingScorePercent() == null ? 60 : req.passingScorePercent();
        Quiz quiz = quizRepository.findByLessonId(lessonId).orElse(null);
        if (quiz != null && !attemptRepository.findByQuizIdOrderBySubmittedAtDesc(quiz.getId()).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This quiz already has attempts and cannot be replaced.");
        }
        if (quiz == null) {
            quiz = new Quiz();
            quiz.setLessonId(lessonId);
            quiz.setCourseId(lesson.getCourseId());
            quiz.setCreatedBy(actor.id());
        }
        quiz.setTitle(req.title().trim());
        quiz.setPassingScorePercent(passing);
        quiz = quizRepository.save(quiz);
        questionRepository.deleteByQuizId(quiz.getId());
        questionRepository.flush();
        int order = 0;
        for (QuestionInput q : req.questions()) {
            validateQuestion(q);
            QuizQuestion entity = new QuizQuestion();
            entity.setQuizId(quiz.getId());
            entity.setType(q.type());
            entity.setPrompt(q.prompt().trim());
            entity.setOrderIndex(order++);
            entity.setPoints(q.points() == null ? 1 : q.points());
            if (q.type() == QuizQuestionType.SHORT_ANSWER) {
                entity.setOptionsJson(null);
                entity.setCorrectAnswerJson(null);
                entity.setTeacherReviewed(true);
            } else {
                entity.setOptionsJson(toJson(q.options()));
                entity.setCorrectAnswerJson(toJson(normalizeCorrect(q)));
                entity.setTeacherReviewed(false);
            }
            questionRepository.save(entity);
        }
        auditService.record(actor.id(), actor.keycloakSubject(), "QUIZ_SAVED", "QUIZ", quiz.getId().toString(), null,
                Map.of("lessonId", lessonId.toString(), "questionCount", req.questions().size()), null);
        return getQuizInternal(actor, lessonId, true);
    }

    private void validateQuestion(QuestionInput q) {
        if (q.prompt() == null || q.prompt().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Every question needs a prompt.");
        switch (q.type()) {
            case SINGLE_CHOICE -> {
                requireOptions(q);
                if (!(q.correctAnswer() instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue()) || n.intValue() < 0 || n.intValue() >= q.options().size()) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "SINGLE_CHOICE correctAnswer must be a valid option index.");
                }
            }
            case MULTIPLE_CHOICE -> {
                requireOptions(q);
                if (!(q.correctAnswer() instanceof List<?> list) || list.isEmpty()) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "MULTIPLE_CHOICE correctAnswer must be a non-empty list of option indices.");
                }
                Set<Integer> seen = new HashSet<>();
                for (Object o : list) {
                    if (!(o instanceof Number n) || n.doubleValue() != Math.rint(n.doubleValue()) || n.intValue() < 0 || n.intValue() >= q.options().size() || !seen.add(n.intValue())) {
                        throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "MULTIPLE_CHOICE correctAnswer contains an invalid option index.");
                    }
                }
            }
            case TRUE_FALSE -> {
                if (!(q.correctAnswer() instanceof Boolean)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "TRUE_FALSE correctAnswer must be true or false.");
            }
            case SHORT_ANSWER -> {
                if (q.correctAnswer() != null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "SHORT_ANSWER questions are teacher-reviewed and must not have an automatic correctAnswer.");
            }
        }
    }
    private void requireOptions(QuestionInput q) {
        if (q.options() == null || q.options().size() < 2 || q.options().size() > 10 || q.options().stream().anyMatch(o -> o == null || o.isBlank())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Choice questions require between 2 and 10 non-blank options.");
        }
    }
    private Object normalizeCorrect(QuestionInput q) {
        if (q.type() == QuizQuestionType.SINGLE_CHOICE) return ((Number) q.correctAnswer()).intValue();
        if (q.type() == QuizQuestionType.MULTIPLE_CHOICE) {
            List<Integer> list = ((List<?>) q.correctAnswer()).stream().map(o -> ((Number) o).intValue()).distinct().sorted().toList();
            return list;
        }
        return q.correctAnswer();
    }

    @Transactional(readOnly = true)
    public QuizDto getQuiz(CurrentUser actor, UUID lessonId) {
        access.requireCanReadLesson(actor, lessonId);
        return getQuizInternal(actor, lessonId, canManageQuiz(actor, lessonId));
    }

    private QuizDto getQuizInternal(CurrentUser actor, UUID lessonId, boolean includeAnswers) {
        Quiz quiz = quizRepository.findByLessonId(lessonId).orElseThrow(() -> ApiException.notFound("Quiz"));
        List<QuestionDto> questions = questionRepository.findByQuizIdOrderByOrderIndexAsc(quiz.getId()).stream().map(q -> new QuestionDto(
                q.getId(), q.getType().name(), q.getPrompt(), q.getOptionsJson() == null ? null : fromJsonList(q.getOptionsJson()),
                includeAnswers && q.getCorrectAnswerJson() != null ? fromJsonObject(q.getCorrectAnswerJson()) : null,
                q.getPoints(), q.getOrderIndex(), q.isTeacherReviewed())).toList();
        int maxScore = questions.stream().mapToInt(q -> q.points() == null ? 0 : q.points()).sum();
        return new QuizDto(quiz.getId(), quiz.getLessonId(), quiz.getTitle(), quiz.getPassingScorePercent(), maxScore, questions);
    }

    private boolean canManageQuiz(CurrentUser actor, UUID lessonId) {
        CourseLesson lesson = access.requireLesson(lessonId);
        Course course = access.requireCourse(lesson.getCourseId());
        return actor.platformAdmin() || access.canEditCourse(actor, course)
                || (course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId()));
    }

    // ---- Attempts ----
    @Transactional
    public AttemptDto submitAttempt(CurrentUser actor, UUID lessonId, SubmitAttemptRequest req) {
        CourseLesson lesson = access.requireCanReadLesson(actor, lessonId);
        Quiz quiz = quizRepository.findByLessonId(lessonId).orElseThrow(() -> ApiException.notFound("Quiz"));
        List<QuizQuestion> questions = questionRepository.findByQuizIdOrderByOrderIndexAsc(quiz.getId());
        Map<UUID, QuizQuestion> byId = new HashMap<>();
        for (QuizQuestion q : questions) byId.put(q.getId(), q);
        Map<UUID, AnswerInput> inputs = new HashMap<>();
        for (AnswerInput a : req.answers()) {
            if (!byId.containsKey(a.questionId())) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Answer references a question that is not part of this quiz.");
            if (inputs.put(a.questionId(), a) != null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Duplicate answer for question " + a.questionId() + ".");
        }
        if (inputs.size() != questions.size()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Every quiz question must be answered.");
        QuizAttempt attempt = new QuizAttempt();
        attempt.setQuizId(quiz.getId());
        attempt.setLessonId(lessonId);
        attempt.setCourseId(lesson.getCourseId());
        attempt.setStudentId(actor.id());
        attempt.setSubmittedAt(Instant.now());
        attempt = attemptRepository.save(attempt);
        int autoScore = 0;
        int maxScore = 0;
        boolean needsReview = false;
        List<QuizAnswer> savedAnswers = new ArrayList<>();
        for (QuizQuestion q : questions) {
            AnswerInput in = inputs.get(q.getId());
            maxScore += q.getPoints();
            QuizAnswer ans = new QuizAnswer();
            ans.setAttemptId(attempt.getId());
            ans.setQuestionId(q.getId());
            Map<String, Object> response = new LinkedHashMap<>();
            switch (q.getType()) {
                case SINGLE_CHOICE, MULTIPLE_CHOICE -> {
                    List<Integer> selected = in.selectedOptions() == null ? List.of() : in.selectedOptions().stream().distinct().sorted().toList();
                    response.put("selectedOptions", selected);
                    Object correct = fromJsonObject(q.getCorrectAnswerJson());
                    boolean ok;
                    if (q.getType() == QuizQuestionType.SINGLE_CHOICE) {
                        int correctIndex = ((Number) correct).intValue();
                        ok = selected.size() == 1 && selected.get(0) == correctIndex;
                    } else {
                        List<Integer> correctList = ((List<?>) correct).stream().map(o -> ((Number) o).intValue()).sorted().toList();
                        ok = !selected.isEmpty() && new HashSet<>(selected).equals(new HashSet<>(correctList));
                    }
                    ans.setCorrect(ok);
                    ans.setAwardedPoints(ok ? q.getPoints() : 0);
                    if (ok) autoScore += q.getPoints();
                }
                case TRUE_FALSE -> {
                    if (in.booleanAnswer() == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "booleanAnswer is required for TRUE_FALSE question.");
                    response.put("booleanAnswer", in.booleanAnswer());
                    Object correct = fromJsonObject(q.getCorrectAnswerJson());
                    boolean ok = Objects.equals(in.booleanAnswer(), correct);
                    ans.setCorrect(ok);
                    ans.setAwardedPoints(ok ? q.getPoints() : 0);
                    if (ok) autoScore += q.getPoints();
                }
                case SHORT_ANSWER -> {
                    if (in.textAnswer() == null || in.textAnswer().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "textAnswer is required for SHORT_ANSWER question.");
                    if (in.textAnswer().length() > 4000) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "textAnswer exceeds 4000 characters.");
                    response.put("textAnswer", in.textAnswer().trim());
                    ans.setCorrect(null);
                    ans.setAwardedPoints(null);
                    needsReview = true;
                }
            }
            ans.setResponseJson(toJson(response));
            savedAnswers.add(answerRepository.save(ans));
        }
        attempt.setMaxScore(maxScore);
        attempt.setAutoScore(autoScore);
        attempt.setScore(autoScore);
        if (needsReview) {
            attempt.setStatus(QuizAttemptStatus.SUBMITTED);
        } else {
            attempt.setStatus(QuizAttemptStatus.REVIEWED);
            attempt.setReviewedAt(Instant.now());
        }
        attempt = attemptRepository.save(attempt);
        auditService.record(actor.id(), actor.keycloakSubject(), "QUIZ_ATTEMPT_SUBMITTED", "QUIZ_ATTEMPT", attempt.getId().toString(), null,
                Map.of("quizId", quiz.getId().toString(), "lessonId", lessonId.toString(), "status", attempt.getStatus().name()), null);
        return toAttemptDto(attempt, savedAnswers);
    }

    @Transactional(readOnly = true)
    public List<AttemptDto> listAttempts(CurrentUser actor, UUID lessonId) {
        access.requireCanReadLesson(actor, lessonId);
        Quiz quiz = quizRepository.findByLessonId(lessonId).orElseThrow(() -> ApiException.notFound("Quiz"));
        boolean manager = canManageQuiz(actor, lessonId);
        List<QuizAttempt> attempts = manager ? attemptRepository.findByQuizIdOrderBySubmittedAtDesc(quiz.getId())
                : attemptRepository.findByLessonIdAndStudentIdOrderBySubmittedAtDesc(lessonId, actor.id());
        return attempts.stream().map(a -> toAttemptDto(a, answerRepository.findByAttemptIdOrderByCreatedAtAsc(a.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public AttemptDto getAttempt(CurrentUser actor, UUID attemptId) {
        QuizAttempt attempt = attemptRepository.findById(attemptId).orElseThrow(() -> ApiException.notFound("Quiz attempt"));
        if (!attempt.getStudentId().equals(actor.id()) && !canManageQuiz(actor, attempt.getLessonId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "You do not have access to this quiz attempt.");
        }
        return toAttemptDto(attempt, answerRepository.findByAttemptIdOrderByCreatedAtAsc(attemptId));
    }

    @Transactional
    public AttemptDto reviewAttempt(CurrentUser actor, UUID attemptId, ReviewAttemptRequest req) {
        QuizAttempt attempt = attemptRepository.findById(attemptId).orElseThrow(() -> ApiException.notFound("Quiz attempt"));
        if (!canManageQuiz(actor, attempt.getLessonId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the course teacher or coordinator can review quiz attempts.");
        }
        if (attempt.getStatus() != QuizAttemptStatus.SUBMITTED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only submitted attempts can be reviewed.");
        Map<UUID, AnswerReview> reviews = new HashMap<>();
        if (req.reviews() != null) for (AnswerReview r : req.reviews()) {
            if (reviews.put(r.answerId(), r) != null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Duplicate review for answer " + r.answerId() + ".");
        }
        List<QuizAnswer> answers = answerRepository.findByAttemptIdOrderByCreatedAtAsc(attemptId);
        List<QuizQuestion> questions = questionRepository.findByQuizIdOrderByOrderIndexAsc(attempt.getQuizId());
        Map<UUID, QuizQuestion> questionById = new HashMap<>();
        for (QuizQuestion q : questions) questionById.put(q.getId(), q);
        int total = 0;
        for (QuizAnswer ans : answers) {
            QuizQuestion q = questionById.get(ans.getQuestionId());
            if (q == null) continue;
            if (ans.getAwardedPoints() == null) {
                AnswerReview r = reviews.get(ans.getId());
                if (r == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A review is required for answer " + ans.getId() + ".");
                if (r.awardedPoints() > q.getPoints()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "awardedPoints cannot exceed " + q.getPoints() + ".");
                ans.setAwardedPoints(r.awardedPoints());
                ans.setCorrect(r.awardedPoints() == q.getPoints());
                ans.setFeedback(r.feedback());
                ans = answerRepository.save(ans);
            }
            total += ans.getAwardedPoints() == null ? 0 : ans.getAwardedPoints();
        }
        attempt.setScore(total);
        attempt.setStatus(QuizAttemptStatus.REVIEWED);
        attempt.setReviewedBy(actor.id());
        attempt.setReviewedAt(Instant.now());
        attempt.setFeedback(req.feedback());
        attempt = attemptRepository.save(attempt);
        auditService.record(actor.id(), actor.keycloakSubject(), "QUIZ_ATTEMPT_REVIEWED", "QUIZ_ATTEMPT", attemptId.toString(),
                null, Map.of("score", attempt.getScore(), "maxScore", attempt.getMaxScore()), req.feedback());
        return toAttemptDto(attempt, answers);
    }

    private AttemptDto toAttemptDto(QuizAttempt a, List<QuizAnswer> answers) {
        List<QuestionDto> questions = questionRepository.findByQuizIdOrderByOrderIndexAsc(a.getQuizId()).stream()
                .map(q -> new QuestionDto(q.getId(), q.getType().name(), q.getPrompt(), null, null, q.getPoints(), q.getOrderIndex(), q.isTeacherReviewed())).toList();
        Map<UUID, Integer> points = new HashMap<>();
        for (QuestionDto q : questions) points.put(q.id(), q.points());
        List<AnswerDto> answerDtos = answers.stream().map(ans -> new AnswerDto(ans.getId(), ans.getQuestionId(),
                ans.getResponseJson() == null ? null : fromJsonMapObject(ans.getResponseJson()), ans.getCorrect(), ans.getAwardedPoints(),
                points.get(ans.getQuestionId()), ans.getFeedback())).toList();
        int percent = a.getMaxScore() == 0 ? 0 : (int) Math.round(100.0 * a.getScore() / a.getMaxScore());
        return new AttemptDto(a.getId(), a.getQuizId(), a.getLessonId(), a.getStudentId(), a.getStatus().name(), a.getScore(), a.getMaxScore(),
                a.getAutoScore(), percent, a.getSubmittedAt(), a.getReviewedBy(), a.getReviewedAt(), a.getFeedback(), answerDtos);
    }

    private List<String> fromJsonList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<List<String>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored quiz JSON is invalid", e); }
    }
    private Object fromJsonObject(String json) {
        if (json == null) return null;
        try { return objectMapper.readValue(json, Object.class); }
        catch (Exception e) { throw new IllegalStateException("Stored quiz JSON is invalid", e); }
    }
    private Map<String, Object> fromJsonMapObject(String json) {
        try { return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored quiz JSON is invalid", e); }
    }
    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize quiz JSON", e); }
    }
}
