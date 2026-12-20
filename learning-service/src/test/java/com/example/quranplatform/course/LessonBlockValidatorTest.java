package com.example.quranplatform.course;

import com.example.quranplatform.blackboard.repository.BlackboardPageRepository;
import com.example.quranplatform.blackboard.repository.BlackboardRepository;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.BlockInput;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.course.repository.CourseRepository;
import com.example.quranplatform.course.repository.QuizRepository;
import com.example.quranplatform.course.service.LessonBlockValidator;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.recitation.repository.TajweedRuleRepository;
import com.example.quranplatform.resource.repository.ResourceRepository;
import com.example.quranplatform.resource.service.ResourceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class LessonBlockValidatorTest {

    @Test
    void blockRegistryContainsExactlyTheTwentySpecifiedTypes() {
        LessonBlockValidator validator = newBlockValidator();
        assertThat(validator.registry()).extracting(LessonBlockValidator.BlockSpec::type).containsExactlyInAnyOrder(
                "TEXT", "QURAN_AYAH", "TAJWEED_RULE", "IMAGE", "DIAGRAM", "YOUTUBE_VIDEO", "EXTERNAL_VIDEO", "AUDIO",
                "BLACKBOARD_REFERENCE", "CALLOUT", "TABS", "ACCORDION", "STEPPER", "FLASHCARD", "QUIZ", "REFLECTION",
                "ASSIGNMENT", "FILE_ATTACHMENT", "RELATED_LESSON", "SLIDE_BREAK");
        assertThat(validator.registry()).allMatch(s -> s.schemaVersion() == 1 && s.maxBytes() > 0);
        assertThat(LessonBlockValidator.BLOCK_SCHEMA_VERSION).isEqualTo(1);
    }

    @Test
    void validatorAcceptsPlainTextAndRejectsActiveOrCopiedContent() {
        LessonBlockValidator validator = newBlockValidator();
        CurrentUser actor = new CurrentUser(UUID.randomUUID(), "sub", "a@test.local", "Teacher", Set.of(), false);
        UUID courseId = UUID.randomUUID();
        UUID lessonId = UUID.randomUUID();

        var validated = validator.validateAll(actor, courseId, lessonId, List.of(
                new BlockInput(null, "TEXT", 1, Map.of("heading", "مقدمة", "text", "نص الدرس"), Map.of("layout", "WIDE")),
                new BlockInput(null, "SLIDE_BREAK", null, Map.of("title", "شريحة جديدة"), null)));
        assertThat(validated).hasSize(2);
        assertThat(validated.get(0).contentJson()).contains("نص الدرس").contains("مقدمة");
        assertThat(validated.get(1).type()).isEqualTo("SLIDE_BREAK");

        assertThatThrownBy(() -> validator.validateAll(actor, courseId, lessonId, List.of(
                new BlockInput(null, "TEXT", 1, Map.of("text", "<script>alert(1)</script>"), null))))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        assertThatThrownBy(() -> validator.validateAll(actor, courseId, lessonId, List.of(
                new BlockInput(null, "TEXT", 1, Map.of("text", "javascript:alert(1)"), null))))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        assertThatThrownBy(() -> validator.validateAll(actor, courseId, lessonId, List.of(
                new BlockInput(null, "UNKNOWN_BLOCK", 1, Map.of("text", "x"), null))))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        UUID quranAyahId = UUID.randomUUID();
        assertThatThrownBy(() -> validator.validateAll(actor, courseId, lessonId, List.of(
                new BlockInput(null, "QURAN_AYAH", 1, Map.of(
                        "editionId", UUID.randomUUID().toString(), "ayahId", quranAyahId.toString(), "text", "copied text"), null))))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("must not embed copied Quran text");
    }

    @Test
    void validatorRejectsDuplicateBlockIdsAndMoreThanOneQuizReference() {
        LessonBlockValidator validator = newBlockValidator();
        CurrentUser actor = new CurrentUser(UUID.randomUUID(), "sub", "a@test.local", "Teacher", Set.of(), false);
        UUID duplicate = UUID.randomUUID();
        assertThatThrownBy(() -> validator.validateAll(actor, UUID.randomUUID(), UUID.randomUUID(), List.of(
                new BlockInput(duplicate, "SLIDE_BREAK", 1, Map.of("title", "a"), null),
                new BlockInput(duplicate, "SLIDE_BREAK", 1, Map.of("title", "b"), null))))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);

        assertThatThrownBy(() -> validator.validateAll(actor, UUID.randomUUID(), UUID.randomUUID(), List.of(
                new BlockInput(null, "QUIZ", 1, Map.of("quizId", UUID.randomUUID().toString()), null),
                new BlockInput(null, "QUIZ", 1, Map.of("quizId", UUID.randomUUID().toString()), null))))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo(ErrorCodes.VALIDATION_FAILED);
    }

    private LessonBlockValidator newBlockValidator() {
        return new LessonBlockValidator(
                new ObjectMapper(),
                mock(QuranInternalClient.class),
                mock(TajweedRuleRepository.class),
                mock(ResourceRepository.class),
                mock(ResourceService.class),
                mock(BlackboardRepository.class),
                mock(BlackboardPageRepository.class),
                mock(QuizRepository.class),
                mock(CourseLessonRepository.class),
                mock(CourseRepository.class));
    }
}
