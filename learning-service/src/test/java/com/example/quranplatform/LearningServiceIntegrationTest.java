package com.example.quranplatform;

import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.bootstrap.LearningStartupSeeder;
import com.example.quranplatform.classroom.client.ClassroomDtos;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.outbox.OutboxEventRepository;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.course.repository.CourseTemplateRepository;
import com.example.quranplatform.course.service.CourseTemplateService;
import com.example.quranplatform.identity.dto.UserSummary;
import com.example.quranplatform.quran.client.QuranInternalClient;
import com.example.quranplatform.quran.dto.AyahInfo;
import com.example.quranplatform.recitation.dto.CorrectionDto;
import com.example.quranplatform.recitation.dto.CreateCorrectionRequest;
import com.example.quranplatform.recitation.dto.StatusChangeRequest;
import com.example.quranplatform.recitation.repository.TajweedRuleRepository;
import com.example.quranplatform.recitation.service.RecitationService;
import com.example.quranplatform.resource.dto.CompleteUploadRequest;
import com.example.quranplatform.resource.dto.DownloadDto;
import com.example.quranplatform.resource.dto.ResourceDto;
import com.example.quranplatform.resource.dto.UploadIntentDto;
import com.example.quranplatform.resource.dto.UploadIntentRequest;
import com.example.quranplatform.resource.entity.ResourcePurpose;
import com.example.quranplatform.resource.service.ResourceService;
import com.example.quranplatform.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = LearningServiceApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.liquibase.enabled=true",
        "app.jobs.enabled=false",
        "app.quran.auto-import-free-warsh=false",
        "app.quran.auto-import-free-warsh-audio=false",
        "app.security.issuer-uri=http://localhost:1/realms/test",
        "app.storage.local-path=/tmp/opencode/test-storage-learning",
        "app.security.token-secret=test-secret"
})
@AutoConfigureMockMvc
@Transactional
class LearningServiceIntegrationTest {
    private static final String INTERNAL_KEY = "dev-internal-api-key-change-me";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestDatabase::jdbcUrl);
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "http://localhost:1/realms/test");
    }

    @MockBean AccessInternalClient access;
    @MockBean ClassroomInternalClient classroom;
    @MockBean QuranInternalClient quran;

    @Autowired MockMvc mockMvc;
    @Autowired LearningStartupSeeder startupSeeder;
    @Autowired TajweedRuleRepository tajweedRuleRepository;
    @Autowired CourseTemplateRepository templateRepository;
    @Autowired CourseTemplateService courseTemplateService;
    @Autowired ResourceService resourceService;
    @Autowired ObjectStorage objectStorage;
    @Autowired RecitationService recitationService;
    @Autowired OutboxEventRepository outboxRepository;

    private CurrentUser user(UUID id, String label) {
        return new CurrentUser(id, "sub-" + label, label + "@test.local", label, Set.of(), false);
    }

    @Test
    void liquibaseSchemaValidatesStartupSeedsAreIdempotentAndInternalApisRequireKey() throws Exception {
        long rules = tajweedRuleRepository.count();
        assertThat(rules).isEqualTo(21);
        assertThat(templateRepository.count()).isGreaterThanOrEqualTo(12);
        assertThat(tajweedRuleRepository.findByCodeIgnoreCase("IQLAB")).isPresent();

        startupSeeder.run(null);
        assertThat(tajweedRuleRepository.count()).isEqualTo(rules);
        assertThat(templateRepository.count()).isGreaterThanOrEqualTo(12);

        assertThat(courseTemplateService.list(null, null, null, null)).hasSizeGreaterThanOrEqualTo(12);
        assertThat(courseTemplateService.list(null, null, null, "التجويد")).isNotEmpty();
        assertThat(courseTemplateService.list(null, null, null, "zzz-no-such-template-zzz")).isEmpty();

        mockMvc.perform(get("/internal/v1/learning/stats"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/internal/v1/learning/stats").header("X-Internal-Api-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableResources").isNumber())
                .andExpect(jsonPath("$.coursesTotal").isNumber());
    }

    @Test
    void resourceUploadLifecycleEnforcesContentTypeSignatureAndReadAccess() {
        UUID groupId = UUID.randomUUID();
        UUID otherGroupId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID studentId = UUID.randomUUID();
        UUID outsiderId = UUID.randomUUID();
        CurrentUser teacher = user(teacherId, "teacher");
        CurrentUser student = user(studentId, "student");
        CurrentUser outsider = user(outsiderId, "outsider");
        when(access.canTeachGroup(teacher, groupId)).thenReturn(true);
        when(access.canViewGroup(student, groupId)).thenReturn(true);
        when(access.findInfo(groupId)).thenReturn(new com.example.quranplatform.group.dto.GroupInfo(groupId, "Group", "UTC",
                com.example.quranplatform.group.entity.GroupStatus.ACTIVE));

        assertThatThrownBy(() -> resourceService.createUploadIntent(student,
                new UploadIntentRequest(groupId, ResourcePurpose.COURSE_MATERIAL, "x", null,
                        "x.pdf", "application/pdf", 10, null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.GROUP_ACCESS_DENIED);

        assertThatThrownBy(() -> resourceService.createUploadIntent(teacher,
                new UploadIntentRequest(groupId, ResourcePurpose.COURSE_MATERIAL, "x", null,
                        "x.html", "text/html", 10, null)))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(org.springframework.http.HttpStatus.UNSUPPORTED_MEDIA_TYPE);

        byte[] pdf = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.UTF_8);
        String checksum = sha256(pdf);
        UploadIntentDto intent = resourceService.createUploadIntent(teacher,
                new UploadIntentRequest(groupId, ResourcePurpose.COURSE_MATERIAL, "ملف PDF", "اختبار",
                        "lesson.pdf", "application/pdf", pdf.length, checksum));
        assertThat(intent.resourceId()).isNotNull();
        assertThat(intent.uploadUrl()).contains("/api/v1/storage/local/upload?token=");
        assertThat(intent.method()).isEqualTo("PUT");

        assertThatThrownBy(() -> resourceService.completeUpload(teacher, intent.resourceId(),
                new CompleteUploadRequest(checksum)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);

        objectStorage.put(intent.objectKey(), pdf, "application/pdf");
        ResourceDto available = resourceService.completeUpload(teacher, intent.resourceId(),
                new CompleteUploadRequest(checksum));
        assertThat(available.status()).isEqualTo("AVAILABLE");
        assertThat(available.scanStatus()).isEqualTo("CLEAN");
        assertThat(available.checksumSha256()).isEqualTo(checksum);

        DownloadDto download = resourceService.download(student, intent.resourceId());
        assertThat(download.url()).contains("/api/v1/storage/local/download?token=");
        assertThat(download.expiresInSeconds()).isPositive();
        assertThatThrownBy(() -> resourceService.download(outsider, intent.resourceId()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

        byte[] badText = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        UploadIntentDto textIntent = resourceService.createUploadIntent(teacher,
                new UploadIntentRequest(groupId, ResourcePurpose.GENERAL, "نص", null,
                        "note.txt", "text/plain", badText.length, sha256(badText)));
        objectStorage.put(textIntent.objectKey(), badText, "text/plain");
        ResourceDto rejected = resourceService.completeUpload(teacher, textIntent.resourceId(),
                new CompleteUploadRequest(sha256(badText)));
        assertThat(rejected.status()).isEqualTo("REJECTED");
        assertThat(rejected.scanStatus()).isEqualTo("REJECTED");
        assertThatThrownBy(() -> resourceService.download(teacher, textIntent.resourceId()))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
    }

    @Test
    void correctionVisibilityAndLifecycleAreStrictlyEnforced() {
        UUID groupId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID teacherId = UUID.randomUUID();
        UUID otherTeacherId = UUID.randomUUID();
        UUID responsibleId = UUID.randomUUID();
        UUID student1Id = UUID.randomUUID();
        UUID student2Id = UUID.randomUUID();
        UUID editionId = UUID.randomUUID();
        UUID ayahId = UUID.randomUUID();
        CurrentUser teacher = user(teacherId, "teacher");
        CurrentUser otherTeacher = user(otherTeacherId, "otherTeacher");
        CurrentUser responsible = user(responsibleId, "responsible");
        CurrentUser student1 = user(student1Id, "student1");
        CurrentUser student2 = user(student2Id, "student2");

        ClassroomDtos.SessionInternal session = new ClassroomDtos.SessionInternal(sessionId, groupId, null,
                Instant.now().plusSeconds(600), Instant.now().plusSeconds(4200), "UTC", "تصحيح", null, null, null,
                "PLANNED", null, null, null, teacherId, false, null, null, null, Instant.now(), Instant.now(), false);
        when(classroom.requireSession(sessionId)).thenReturn(session);
        when(access.canTeachGroup(teacher, groupId)).thenReturn(true);
        when(access.wasStudentInGroup(student1Id, groupId, session.scheduledLocalDate())).thenReturn(true);
        when(access.requireUser(student1Id)).thenReturn(new UserSummary(student1Id, "student1", "student1@test.local", "ar"));
        when(quran.requireAyahById(ayahId)).thenReturn(new AyahInfo(ayahId, editionId, 1, 1, "بسم الله", 1, 1, 1));

        CorrectionDto draft = recitationService.create(teacher, sessionId,
                new CreateCorrectionRequest(student1Id, ayahId, editionId, null, null,
                        null, null, null, "ملاحظة على المد", "توضيح", "تدريب"));

        assertThat(draft.status()).isEqualTo("DRAFT");
        assertThatThrownBy(() -> recitationService.get(student1, draft.id()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> recitationService.resolve(teacher, draft.id(), new StatusChangeRequest(null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);

        CorrectionDto published = recitationService.publish(teacher, draft.id());
        assertThat(published.status()).isEqualTo("OPEN");
        assertThat(published.publishedAt()).isNotNull();
        assertThat(outboxRepository.findByIdempotencyKey("correction-published:" + draft.id() + ":1"))
                .isPresent().get().extracting("eventType").isEqualTo("CORRECTION_PUBLISHED");

        assertThat(recitationService.get(student1, draft.id()).id()).isEqualTo(draft.id());
        assertThatThrownBy(() -> recitationService.get(student2, draft.id()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> recitationService.get(otherTeacher, draft.id()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
        assertThatThrownBy(() -> recitationService.get(responsible, draft.id()))
                .isInstanceOf(ApiException.class).extracting("status").isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);

        CorrectionDto practiced = recitationService.recordPractice(student1, draft.id(), new StatusChangeRequest("تدربت عليه"));
        assertThat(practiced.status()).isEqualTo("PRACTICED");
        assertThat(practiced.lastPracticeBy()).isEqualTo(student1Id);

        assertThatThrownBy(() -> recitationService.resolve(student1, draft.id(), new StatusChangeRequest(null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.GROUP_ACCESS_DENIED);

        CorrectionDto resolved = recitationService.resolve(teacher, draft.id(), new StatusChangeRequest("أتقن"));
        assertThat(resolved.status()).isEqualTo("RESOLVED");
        assertThat(resolved.resolvedBy()).isEqualTo(teacherId);
        assertThatThrownBy(() -> recitationService.resolve(teacher, draft.id(), new StatusChangeRequest(null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);
        assertThatThrownBy(() -> recitationService.recordPractice(student1, draft.id(), new StatusChangeRequest(null)))
                .isInstanceOf(ApiException.class).extracting("code").isEqualTo(ErrorCodes.INVALID_STATE);

        CorrectionDto reopened = recitationService.reopen(teacher, draft.id(), new StatusChangeRequest("إعادة"));
        assertThat(reopened.status()).isEqualTo("OPEN");
        assertThat(reopened.resolvedAt()).isNull();
        assertThat(recitationService.listMine(student1, "OPEN")).hasSize(1);
    }

    private String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
    @Test
    void exposesOwnOpenApiSliceForAggregatedContract() throws Exception {
        String yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Path target = java.nio.file.Path.of("target", "openapi.yaml");
        java.nio.file.Files.createDirectories(target.getParent());
        java.nio.file.Files.writeString(target, yaml, java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(yaml)
                .as("OpenAPI contract")
                .contains("openapi: 3.")
                .contains("bearerAuth")
                .doesNotContain("/internal/v1");
        for (String path : java.util.List.of(
                "/api/v1/course-templates",
                "/api/v1/course-templates/{templateId}",
                "/api/v1/groups/{groupId}/courses",
                "/api/v1/courses/{courseId}",
                "/api/v1/courses/{courseId}/versions",
                "/api/v1/courses/{courseId}/lessons/{lessonId}",
                "/api/v1/lessons/{lessonId}/blocks",
                "/api/v1/lessons/{lessonId}/quiz",
                "/api/v1/lessons/{lessonId}/progress",
                "/api/v1/lessons/{lessonId}/bookmarks",
                "/api/v1/lessons/{lessonId}/notes",
                "/api/v1/course-exports/{jobId}",
                "/api/v1/course-exports/{jobId}/download",
                "/api/v1/sessions/{sessionId}/assignments",
                "/api/v1/sessions/{sessionId}/corrections",
                "/api/v1/sessions/{sessionId}/blackboards",
                "/api/v1/blackboards/{boardId}",
                "/api/v1/blackboards/{boardId}/pages",
                "/api/v1/blackboard-pages/{pageId}",
                "/api/v1/blackboard-pages/{pageId}/document",
                "/api/v1/blackboard-pages/{pageId}/versions",
                "/api/v1/corrections/{correctionId}",
                "/api/v1/tajweed-rules",
                "/api/v1/admin/tajweed-rules",
                "/api/v1/admin/tajweed-rules/{ruleId}",
                "/api/v1/resources/upload-intents",
                "/api/v1/resources/{resourceId}/complete",
                "/api/v1/resources/{resourceId}",
                "/api/v1/resources/{resourceId}/download",
                "/api/v1/storage/local/upload",
                "/api/v1/storage/local/download",
                "/api/v1/assignments/{assignmentId}",
                "/api/v1/submissions/{submissionId}",
                "/api/v1/submissions/{submissionId}/review"
        )) {
            org.assertj.core.api.Assertions.assertThat(yaml).as("OpenAPI path " + path).contains(path + ":");
        }
    }

}
