package com.example.quranplatform.course.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.events.DomainEventType;
import com.example.quranplatform.common.outbox.OutboxService;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.AssignCourseRequest;
import com.example.quranplatform.course.dto.BlockInput;
import com.example.quranplatform.course.dto.CourseAnalyticsDto;
import com.example.quranplatform.course.dto.CourseAssignmentDto;
import com.example.quranplatform.course.dto.CourseDetailDto;
import com.example.quranplatform.course.dto.CourseSummaryDto;
import com.example.quranplatform.course.dto.CourseVersionDto;
import com.example.quranplatform.course.dto.CreateGroupCourseRequest;
import com.example.quranplatform.course.dto.CreateLessonRequest;
import com.example.quranplatform.course.dto.CreateModuleRequest;
import com.example.quranplatform.course.dto.DuplicateCourseRequest;
import com.example.quranplatform.course.dto.FromTemplateRequest;
import com.example.quranplatform.course.dto.LessonSummaryDto;
import com.example.quranplatform.course.dto.ModuleDto;
import com.example.quranplatform.course.dto.PatchLessonRequest;
import com.example.quranplatform.course.dto.PatchModuleRequest;
import com.example.quranplatform.course.dto.UpdateCourseRequest;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseGroupAssignment;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.CourseModule;
import com.example.quranplatform.course.entity.CourseScope;
import com.example.quranplatform.course.entity.CourseStatus;
import com.example.quranplatform.course.entity.CourseTemplate;
import com.example.quranplatform.course.entity.CourseTemplateStatus;
import com.example.quranplatform.course.entity.CourseVersion;
import com.example.quranplatform.course.entity.LessonBlock;
import com.example.quranplatform.course.entity.LessonProgress;
import com.example.quranplatform.course.entity.LessonProgressStatus;
import com.example.quranplatform.course.entity.Quiz;
import com.example.quranplatform.course.entity.QuizAttempt;
import com.example.quranplatform.course.entity.QuizQuestion;
import com.example.quranplatform.course.entity.VersionStatus;
import com.example.quranplatform.course.repository.CourseGroupAssignmentRepository;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.course.repository.CourseModuleRepository;
import com.example.quranplatform.course.repository.CourseRepository;
import com.example.quranplatform.course.repository.CourseTemplateRepository;
import com.example.quranplatform.course.repository.CourseVersionRepository;
import com.example.quranplatform.course.repository.LessonBlockRepository;
import com.example.quranplatform.course.repository.LessonProgressRepository;
import com.example.quranplatform.course.repository.QuizAttemptRepository;
import com.example.quranplatform.course.repository.QuizQuestionRepository;
import com.example.quranplatform.course.repository.QuizRepository;
import com.example.quranplatform.course.service.CourseAccessService;
import com.example.quranplatform.course.service.CourseService;
import com.example.quranplatform.course.service.CourseTemplateService;
import com.example.quranplatform.course.service.LessonBlockValidator;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {
    private final CourseRepository courseRepository;
    private final CourseVersionRepository versionRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseLessonRepository lessonRepository;
    private final LessonBlockRepository blockRepository;
    private final CourseGroupAssignmentRepository assignmentRepository;
    private final CourseTemplateRepository templateRepository;
    private final QuizRepository quizRepository;
    private final QuizQuestionRepository questionRepository;
    private final LessonProgressRepository progressRepository;
    private final QuizAttemptRepository attemptRepository;
    private final CourseAccessService access;
    private final CourseTemplateService templateService;
    private final LessonBlockValidator blockValidator;
    private final AccessInternalClient groupAccess;
    private final AuditService auditService;
    private final OutboxService outboxService;
    private final ObjectMapper objectMapper;

    // ---- DTOs ----

    // ---- Mapping ----
    private CourseSummaryDto toSummary(Course c) {
        CourseVersion current = c.getCurrentVersionId() == null ? null : versionRepository.findById(c.getCurrentVersionId()).orElse(null);
        CourseVersion draft = versionRepository.findFirstByCourseIdAndStatusOrderByVersionNumberDesc(c.getId(), VersionStatus.DRAFT).orElse(null);
        List<UUID> assignedGroups = assignmentRepository.findByCourseId(c.getId()).stream().map(CourseGroupAssignment::getGroupId).distinct().toList();
        return new CourseSummaryDto(c.getId(), c.getTitle(), c.getDescription(), c.getOwnerId(), c.getScopeType().name(), c.getGroupId(),
                c.getStatus().name(), c.getCurrentVersionId(), current == null ? null : current.getVersionNumber(), draft != null,
                assignedGroups, c.getCreatedAt(), c.getUpdatedAt());
    }

    private ModuleDto toModuleDto(CourseModule m) {
        List<LessonSummaryDto> lessons = lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(m.getId()).stream()
                .map(l -> new LessonSummaryDto(l.getId(), l.getCourseModuleId(), l.getTitle(), l.getDurationMinutes(), l.getOrderIndex(), l.getStatus(), l.getContentVersion()))
                .toList();
        return new ModuleDto(m.getId(), m.getTitle(), m.getOrderIndex(), lessons);
    }

    private CourseVersionDto toVersionDto(CourseVersion v) {
        return new CourseVersionDto(v.getId(), v.getCourseId(), v.getVersionNumber(), v.getStatus().name(), v.getPublishedAt(), v.getPublishedBy(),
                v.getCreatedBy(), v.getContentSchemaVersion(), v.getCreatedAt());
    }

    private CourseAssignmentDto toAssignmentDto(CourseGroupAssignment a) {
        return new CourseAssignmentDto(a.getId(), a.getCourseId(), a.getCourseVersionId(), a.getGroupId(), a.getAssignedAt(), a.getAssignedBy(), a.getAvailableFrom(), a.getAvailableUntil());
    }

    // ---- Queries ----
    @Transactional(readOnly = true)
    public List<CourseSummaryDto> listForGroup(CurrentUser actor, UUID groupId, boolean includeUnpublished) {
        groupAccess.requireCanViewGroup(actor, groupId);
        boolean manager = actor.platformAdmin() || groupAccess.canTeachGroup(actor, groupId) || groupAccess.canCoordinateGroup(actor, groupId);
        boolean showDrafts = includeUnpublished && manager;
        Map<UUID, Course> result = new LinkedHashMap<>();
        for (Course c : courseRepository.findByGroupIdOrderByCreatedAtDesc(groupId)) {
            if (c.getStatus() == CourseStatus.ARCHIVED && !manager) continue;
            if (c.getStatus() == CourseStatus.DRAFT && !showDrafts) continue;
            result.put(c.getId(), c);
        }
        for (CourseGroupAssignment a : assignmentRepository.findByGroupId(groupId)) {
            Course c = courseRepository.findById(a.getCourseId()).orElse(null);
            if (c == null || result.containsKey(c.getId())) continue;
            if (!access.canReadCourse(actor, c)) continue;
            if (c.getStatus() == CourseStatus.ARCHIVED) continue;
            if (c.getStatus() == CourseStatus.DRAFT && !showDrafts) continue;
            result.put(c.getId(), c);
        }
        return result.values().stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public CourseDetailDto getCourse(CurrentUser actor, UUID courseId) {
        Course course = access.requireCourse(courseId);
        access.requireCanReadCourse(actor, course);
        CourseVersion version = access.resolveReadableVersion(actor, course);
        List<ModuleDto> modules = version == null ? List.of()
                : moduleRepository.findByCourseVersionIdOrderByOrderIndexAsc(version.getId()).stream().map(this::toModuleDto).toList();
        CourseVersion current = course.getCurrentVersionId() == null ? null : versionRepository.findById(course.getCurrentVersionId()).orElse(null);
        List<UUID> assignedGroups = assignmentRepository.findByCourseId(course.getId()).stream().map(CourseGroupAssignment::getGroupId).distinct().toList();
        return new CourseDetailDto(course.getId(), course.getTitle(), course.getDescription(), course.getOwnerId(), course.getScopeType().name(),
                course.getGroupId(), course.getStatus().name(), version == null ? null : version.getId(),
                version == null ? null : version.getVersionNumber(), version == null ? null : version.getStatus().name(), assignedGroups,
                access.canEditCourse(actor, course), modules, course.getCreatedAt(), course.getUpdatedAt());
    }

    // ---- Creation ----
    @Transactional
    public CourseDetailDto createGroupCourse(CurrentUser actor, UUID groupId, CreateGroupCourseRequest req) {
        groupAccess.requireCanTeachGroup(actor, groupId);
        groupAccess.requireActiveGroup(groupId);
        Course course = createCourseEntity(actor, req.title().trim(), req.description(), CourseScope.GROUP, groupId, null);
        CourseVersion version = createEmptyVersion(course, actor.id());
        course.setCurrentVersionId(version.getId());
        courseRepository.save(course);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_CREATED", "COURSE", course.getId().toString(), null,
                Map.of("scope", "GROUP", "groupId", groupId.toString()), null);
        return new CourseDetailDto(course.getId(), course.getTitle(), course.getDescription(), course.getOwnerId(), course.getScopeType().name(),
                course.getGroupId(), course.getStatus().name(), version.getId(), version.getVersionNumber(), version.getStatus().name(), List.of(),
                true, List.of(), course.getCreatedAt(), course.getUpdatedAt());
    }

    @Transactional
    public CourseDetailDto createFromTemplate(CurrentUser actor, FromTemplateRequest req) {
        CourseTemplate template = templateRepository.findById(req.templateId()).orElseThrow(() -> ApiException.notFound("Course template"));
        if (template.getStatus() != CourseTemplateStatus.ACTIVE) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This course template is archived.");
        UUID groupId = null;
        if (req.scope() == CourseScope.GROUP) {
            List<UUID> groupIds = req.groupIds() == null ? List.of() : req.groupIds();
            if (groupIds.size() != 1) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Group-scoped courses require exactly one groupId. Use duplicate to create courses for additional groups.");
            groupId = groupIds.get(0);
            groupAccess.requireCanTeachGroup(actor, groupId);
            groupAccess.requireActiveGroup(groupId);
        } else {
            if (req.groupIds() != null && !req.groupIds().isEmpty()) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Shared catalog courses are not created for groups directly. Publish the course and assign it to groups afterwards.");
            }
            if (!actor.platformAdmin() && !groupAccess.hasAnyActiveTeacherRole(actor.id(), LocalDate.now())) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Only platform administrators or active teachers may create shared catalog courses.");
            }
        }
        Course course = createCourseEntity(actor, req.title().trim(), req.description() == null ? template.getDescription() : req.description(),
                req.scope(), groupId, template.getId());
        CourseVersion version = createEmptyVersion(course, actor.id());
        course.setCurrentVersionId(version.getId());
        courseRepository.save(course);
        instantiateTemplate(actor, course, version, template);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_CREATED_FROM_TEMPLATE", "COURSE", course.getId().toString(), null,
                Map.of("templateId", template.getId().toString(), "templateKey", template.getTemplateKey(), "scope", req.scope().name()), null);
        CourseDetailDto detail = getCourse(actor, course.getId());
        return detail;
    }

    private Course createCourseEntity(CurrentUser actor, String title, String description, CourseScope scope, UUID groupId, UUID templateId) {
        Course c = new Course();
        c.setTitle(title);
        c.setDescription(description);
        c.setOwnerId(actor.id());
        c.setScopeType(scope);
        c.setGroupId(groupId);
        c.setStatus(CourseStatus.DRAFT);
        c.setCreatedBy(actor.id());
        c.setSourceTemplateId(templateId);
        return courseRepository.save(c);
    }

    private CourseVersion createEmptyVersion(Course course, UUID actorId) {
        int next = versionRepository.findFirstByCourseIdOrderByVersionNumberDesc(course.getId()).map(v -> v.getVersionNumber() + 1).orElse(1);
        CourseVersion v = new CourseVersion();
        v.setCourseId(course.getId());
        v.setVersionNumber(next);
        v.setStatus(VersionStatus.DRAFT);
        v.setCreatedBy(actorId);
        v.setContentSchemaVersion(1);
        return versionRepository.save(v);
    }

    @SuppressWarnings("unchecked")
    private void instantiateTemplate(CurrentUser actor, Course course, CourseVersion version, CourseTemplate template) {
        Map<String, Object> content = fromJsonMap(template.getDefaultContentJson());
        Object modulesObj = content.get("modules");
        if (!(modulesObj instanceof List<?> modules)) return;
        int moduleOrder = 0;
        for (Object mo : modules) {
            Map<String, Object> m = (Map<String, Object>) mo;
            CourseModule module = new CourseModule();
            module.setCourseVersionId(version.getId());
            module.setTitle(String.valueOf(m.get("title")));
            module.setOrderIndex(moduleOrder++);
            module = moduleRepository.save(module);
            Object lessonsObj = m.get("lessons");
            if (!(lessonsObj instanceof List<?> lessons)) continue;
            int lessonOrder = 0;
            for (Object lo : lessons) {
                Map<String, Object> l = (Map<String, Object>) lo;
                CourseLesson lesson = new CourseLesson();
                lesson.setCourseModuleId(module.getId());
                lesson.setCourseId(course.getId());
                lesson.setTitle(String.valueOf(l.get("title")));
                if (l.get("durationMinutes") instanceof Number n) lesson.setDurationMinutes(n.intValue());
                if (l.get("objectives") != null) lesson.setObjectivesJson(toJson(l.get("objectives")));
                lesson.setOrderIndex(lessonOrder++);
                lesson.setStatus("ACTIVE");
                lesson = lessonRepository.save(lesson);
                Object blocksObj = l.get("blocks");
                if (blocksObj instanceof List<?> blocks && !blocks.isEmpty()) {
                    List<BlockInput> inputs = new ArrayList<>();
                    for (Object bo : blocks) {
                        Map<String, Object> b = (Map<String, Object>) bo;
                        inputs.add(new BlockInput(null, String.valueOf(b.get("type")), null,
                                (Map<String, Object>) b.get("content"), (Map<String, Object>) b.get("settings")));
                    }
                    var validated = blockValidator.validateAll(actor, course.getId(), lesson.getId(), inputs);
                    saveBlocks(lesson.getId(), validated);
                }
            }
        }
    }

    @Transactional
    public CourseSummaryDto updateCourse(CurrentUser actor, UUID courseId, UpdateCourseRequest req) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        if (course.getStatus() == CourseStatus.ARCHIVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived courses cannot be edited.");
        CourseSummaryDto before = toSummary(course);
        if (req.title() != null && !req.title().isBlank()) course.setTitle(req.title().trim());
        if (req.description() != null) course.setDescription(req.description());
        Course saved = courseRepository.save(course);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_UPDATED", "COURSE", courseId.toString(), before, toSummary(saved), null);
        return toSummary(saved);
    }

    @Transactional
    public CourseDetailDto duplicate(CurrentUser actor, UUID sourceCourseId, DuplicateCourseRequest req) {
        Course source = access.requireCourse(sourceCourseId);
        access.requireCanReadCourse(actor, source);
        groupAccess.requireCanTeachGroup(actor, req.targetGroupId());
        groupAccess.requireActiveGroup(req.targetGroupId());
        CourseVersion sourceVersion = access.resolveReadableVersion(actor, source);
        if (sourceVersion == null) sourceVersion = versionRepository.findFirstByCourseIdOrderByVersionNumberDesc(sourceCourseId).orElseThrow(() -> ApiException.notFound("Course version"));
        Course copy = createCourseEntity(actor, req.title().trim(), source.getDescription(), CourseScope.GROUP, req.targetGroupId(), source.getSourceTemplateId());
        CourseVersion version = createEmptyVersion(copy, actor.id());
        copy.setCurrentVersionId(version.getId());
        courseRepository.save(copy);
        cloneVersionContent(actor, sourceVersion, copy, version);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_DUPLICATED", "COURSE", copy.getId().toString(),
                Map.of("sourceCourseId", sourceCourseId.toString(), "sourceVersionId", sourceVersion.getId().toString()),
                Map.of("groupId", req.targetGroupId().toString()), null);
        return getCourse(actor, copy.getId());
    }

    @Transactional
    public CourseDetailDto createNewDraftVersion(CurrentUser actor, UUID courseId) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        if (course.getStatus() == CourseStatus.ARCHIVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived courses cannot receive new versions.");
        CourseVersion latest = versionRepository.findFirstByCourseIdOrderByVersionNumberDesc(courseId).orElseThrow(() -> ApiException.notFound("Course version"));
        if (latest.getStatus() == VersionStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This course already has a draft version. Edit or publish it before creating another version.");
        }
        CourseVersion draft = createEmptyVersion(course, actor.id());
        cloneVersionContent(actor, latest, course, draft);
        course.setCurrentVersionId(draft.getId());
        courseRepository.save(course);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_VERSION_CREATED", "COURSE_VERSION", draft.getId().toString(),
                Map.of("fromVersionId", latest.getId().toString()), Map.of("versionNumber", draft.getVersionNumber()), null);
        return getCourse(actor, courseId);
    }

    // ---- Version content cloning ----
    private void cloneVersionContent(CurrentUser actor, CourseVersion source, Course targetCourse, CourseVersion targetVersion) {
        Map<UUID, UUID> lessonMap = new HashMap<>();
        Map<UUID, UUID> quizMap = new HashMap<>();
        List<CourseModule> sourceModules = moduleRepository.findByCourseVersionIdOrderByOrderIndexAsc(source.getId());
        List<LessonBlock> pendingBlocks = new ArrayList<>();
        Map<UUID, UUID> blockLessonMap = new HashMap<>();
        for (CourseModule sm : sourceModules) {
            CourseModule nm = new CourseModule();
            nm.setCourseVersionId(targetVersion.getId());
            nm.setTitle(sm.getTitle());
            nm.setOrderIndex(sm.getOrderIndex());
            nm = moduleRepository.save(nm);
            for (CourseLesson sl : lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(sm.getId())) {
                CourseLesson nl = new CourseLesson();
                nl.setCourseModuleId(nm.getId());
                nl.setCourseId(targetCourse.getId());
                nl.setTitle(sl.getTitle());
                nl.setDurationMinutes(sl.getDurationMinutes());
                nl.setObjectivesJson(sl.getObjectivesJson());
                nl.setOrderIndex(sl.getOrderIndex());
                nl.setStatus(sl.getStatus());
                nl.setContentVersion(0);
                nl = lessonRepository.save(nl);
                lessonMap.put(sl.getId(), nl.getId());
                // Copy quiz for the lesson
                var oldQuizOpt = quizRepository.findByLessonId(sl.getId());
                if (oldQuizOpt.isPresent()) {
                    Quiz oq = oldQuizOpt.get();
                    Quiz nq = new Quiz();
                    nq.setLessonId(nl.getId());
                    nq.setCourseId(targetCourse.getId());
                    nq.setTitle(oq.getTitle());
                    nq.setPassingScorePercent(oq.getPassingScorePercent());
                    nq.setCreatedBy(actor.id());
                    nq = quizRepository.save(nq);
                    quizMap.put(oq.getId(), nq.getId());
                    for (QuizQuestion oqq : questionRepository.findByQuizIdOrderByOrderIndexAsc(oq.getId())) {
                        QuizQuestion nqq = new QuizQuestion();
                        nqq.setQuizId(nq.getId());
                        nqq.setType(oqq.getType());
                        nqq.setPrompt(oqq.getPrompt());
                        nqq.setOptionsJson(oqq.getOptionsJson());
                        nqq.setCorrectAnswerJson(oqq.getCorrectAnswerJson());
                        nqq.setPoints(oqq.getPoints());
                        nqq.setOrderIndex(oqq.getOrderIndex());
                        nqq.setTeacherReviewed(oqq.isTeacherReviewed());
                        questionRepository.save(nqq);
                    }
                }
                for (LessonBlock ob : blockRepository.findByLessonIdOrderByOrderIndexAsc(sl.getId())) {
                    pendingBlocks.add(ob);
                    blockLessonMap.put(ob.getId(), nl.getId());
                }
            }
        }
        // Second pass: blocks with remapped references.
        for (LessonBlock ob : pendingBlocks) {
            LessonBlock nb = new LessonBlock();
            nb.setLessonId(blockLessonMap.get(ob.getId()));
            nb.setType(ob.getType());
            nb.setSchemaVersion(ob.getSchemaVersion());
            nb.setOrderIndex(ob.getOrderIndex());
            nb.setContentJson(remapBlockContent(ob, lessonMap, quizMap));
            nb.setSettingsJson(ob.getSettingsJson());
            blockRepository.save(nb);
        }
    }

    private String remapBlockContent(LessonBlock block, Map<UUID, UUID> lessonMap, Map<UUID, UUID> quizMap) {
        try {
            Map<String, Object> content = fromJsonMap(block.getContentJson());
            boolean changed = false;
            if ("QUIZ".equals(block.getType()) && content.get("quizId") != null) {
                UUID old = UUID.fromString(String.valueOf(content.get("quizId")));
                UUID mapped = quizMap.get(old);
                if (mapped != null) { content.put("quizId", mapped.toString()); changed = true; }
            }
            if ("RELATED_LESSON".equals(block.getType()) && content.get("lessonId") != null) {
                UUID old = UUID.fromString(String.valueOf(content.get("lessonId")));
                UUID mapped = lessonMap.get(old);
                if (mapped != null) { content.put("lessonId", mapped.toString()); changed = true; }
            }
            return changed ? toJson(content) : block.getContentJson();
        } catch (Exception e) {
            return block.getContentJson();
        }
    }

    // ---- Modules & lessons (draft versions only) ----
    @Transactional
    public ModuleDto addModule(CurrentUser actor, UUID courseId, CreateModuleRequest req) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        CourseVersion version = requireDraftVersion(course);
        List<CourseModule> existing = moduleRepository.findByCourseVersionIdOrderByOrderIndexAsc(version.getId());
        CourseModule m = new CourseModule();
        m.setCourseVersionId(version.getId());
        m.setTitle(req.title().trim());
        m.setOrderIndex(existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getOrderIndex() + 1);
        m = moduleRepository.save(m);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_MODULE_CREATED", "COURSE_MODULE", m.getId().toString(), null,
                Map.of("courseId", courseId.toString(), "title", m.getTitle()), null);
        return toModuleDto(m);
    }

    @Transactional
    public ModuleDto renameModule(CurrentUser actor, UUID moduleId, PatchModuleRequest req) {
        CourseModule m = moduleRepository.findById(moduleId).orElseThrow(() -> ApiException.notFound("Course module"));
        Course course = access.requireCanEditCourse(actor, access.requireCourse(requireCourseIdForModule(m)));
        requireDraftVersion(course);
        m.setTitle(req.title().trim());
        m = moduleRepository.save(m);
        return toModuleDto(m);
    }

    private UUID requireCourseIdForModule(CourseModule m) {
        return versionRepository.findById(m.getCourseVersionId()).orElseThrow(() -> ApiException.notFound("Course version")).getCourseId();
    }

    @Transactional
    public void deleteModule(CurrentUser actor, UUID moduleId) {
        CourseModule m = moduleRepository.findById(moduleId).orElseThrow(() -> ApiException.notFound("Course module"));
        Course course = access.requireCanEditCourse(actor, access.requireCourse(requireCourseIdForModule(m)));
        requireDraftVersion(course);
        for (CourseLesson l : lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(moduleId)) {
            blockRepository.deleteByLessonId(l.getId());
            var quizOpt = quizRepository.findByLessonId(l.getId());
            if (quizOpt.isPresent()) {
                questionRepository.deleteByQuizId(quizOpt.get().getId());
                quizRepository.delete(quizOpt.get());
            }
            lessonRepository.delete(l);
        }
        moduleRepository.delete(m);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_MODULE_DELETED", "COURSE_MODULE", moduleId.toString(), Map.of("title", m.getTitle()), null, null);
    }

    @Transactional
    public LessonSummaryDto addLesson(CurrentUser actor, UUID moduleId, CreateLessonRequest req) {
        CourseModule m = moduleRepository.findById(moduleId).orElseThrow(() -> ApiException.notFound("Course module"));
        Course course = access.requireCanEditCourse(actor, access.requireCourse(requireCourseIdForModule(m)));
        requireDraftVersion(course);
        List<CourseLesson> existing = lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(moduleId);
        CourseLesson l = new CourseLesson();
        l.setCourseModuleId(moduleId);
        l.setCourseId(course.getId());
        l.setTitle(req.title().trim());
        l.setDurationMinutes(req.durationMinutes());
        if (req.objectives() != null) l.setObjectivesJson(toJson(req.objectives()));
        l.setOrderIndex(existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getOrderIndex() + 1);
        l.setStatus("ACTIVE");
        l = lessonRepository.save(l);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_LESSON_CREATED", "COURSE_LESSON", l.getId().toString(), null,
                Map.of("courseId", course.getId().toString(), "title", l.getTitle()), null);
        return new LessonSummaryDto(l.getId(), l.getCourseModuleId(), l.getTitle(), l.getDurationMinutes(), l.getOrderIndex(), l.getStatus(), l.getContentVersion());
    }

    @Transactional
    public LessonSummaryDto patchLesson(CurrentUser actor, UUID lessonId, PatchLessonRequest req) {
        CourseLesson l = access.requireCanEditLesson(actor, lessonId);
        if (req.title() != null && !req.title().isBlank()) l.setTitle(req.title().trim());
        if (req.durationMinutes() != null) l.setDurationMinutes(req.durationMinutes());
        if (req.objectives() != null) l.setObjectivesJson(toJson(req.objectives()));
        l = lessonRepository.save(l);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_LESSON_UPDATED", "COURSE_LESSON", lessonId.toString(), null,
                Map.of("title", l.getTitle()), null);
        return new LessonSummaryDto(l.getId(), l.getCourseModuleId(), l.getTitle(), l.getDurationMinutes(), l.getOrderIndex(), l.getStatus(), l.getContentVersion());
    }

    @Transactional
    public void deleteLesson(CurrentUser actor, UUID lessonId) {
        CourseLesson l = access.requireCanEditLesson(actor, lessonId);
        blockRepository.deleteByLessonId(lessonId);
        var quizOpt = quizRepository.findByLessonId(lessonId);
        if (quizOpt.isPresent()) {
            questionRepository.deleteByQuizId(quizOpt.get().getId());
            quizRepository.delete(quizOpt.get());
        }
        lessonRepository.delete(l);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_LESSON_DELETED", "COURSE_LESSON", lessonId.toString(), Map.of("title", l.getTitle()), null, null);
    }

    private CourseVersion requireDraftVersion(Course course) {
        if (course.getStatus() == CourseStatus.ARCHIVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived courses cannot be edited.");
        CourseVersion version = course.getCurrentVersionId() == null ? versionRepository.findFirstByCourseIdOrderByVersionNumberDesc(course.getId()).orElse(null)
                : versionRepository.findById(course.getCurrentVersionId()).orElse(null);
        if (version == null || version.getStatus() != VersionStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This course has no editable draft version. Create a new draft version first.");
        }
        return version;
    }

    private void saveBlocks(UUID lessonId, List<LessonBlockValidator.ValidatedBlock> validated) {
        for (var vb : validated) {
            LessonBlock b = new LessonBlock();
            if (vb.id() != null) b.setId(vb.id());
            b.setLessonId(lessonId);
            b.setType(vb.type());
            b.setSchemaVersion(vb.schemaVersion());
            b.setOrderIndex(vb.orderIndex());
            b.setContentJson(vb.contentJson());
            b.setSettingsJson(vb.settingsJson());
            blockRepository.save(b);
        }
    }

    // ---- Versions ----
    @Transactional(readOnly = true)
    public List<CourseVersionDto> listVersions(CurrentUser actor, UUID courseId) {
        Course course = access.requireCanReadCourse(actor, access.requireCourse(courseId));
        if (course.getScopeType() == CourseScope.GROUP && !(actor.platformAdmin() || groupAccess.canTeachGroup(actor, course.getGroupId()) || groupAccess.canCoordinateGroup(actor, course.getGroupId()))) {
            // students see only published versions
            return versionRepository.findByCourseIdOrderByVersionNumberDesc(courseId).stream().filter(v -> v.getStatus() == VersionStatus.PUBLISHED).map(this::toVersionDto).toList();
        }
        return versionRepository.findByCourseIdOrderByVersionNumberDesc(courseId).stream().map(this::toVersionDto).toList();
    }

    @Transactional
    public CourseVersionDto publishCurrent(CurrentUser actor, UUID courseId) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        CourseVersion version = versionRepository.findFirstByCourseIdAndStatusOrderByVersionNumberDesc(courseId, VersionStatus.DRAFT)
                .or(() -> course.getCurrentVersionId() == null ? java.util.Optional.empty() : versionRepository.findById(course.getCurrentVersionId()))
                .orElseThrow(() -> ApiException.notFound("Course version"));
        return publishVersion(actor, courseId, version.getId());
    }

    @Transactional
    public CourseVersionDto publishVersion(CurrentUser actor, UUID courseId, UUID versionId) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        if (course.getStatus() == CourseStatus.ARCHIVED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived courses cannot be published.");
        CourseVersion version = access.requireVersionOfCourse(course, versionId);
        if (version.getStatus() != VersionStatus.DRAFT) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only draft versions can be published.");
        }
        List<CourseModule> modules = moduleRepository.findByCourseVersionIdOrderByOrderIndexAsc(versionId);
        if (modules.isEmpty()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A course version must contain at least one module before publishing.");
        int lessonCount = 0;
        for (CourseModule m : modules) {
            if (m.getTitle() == null || m.getTitle().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Every module must have a title.");
            for (CourseLesson l : lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(m.getId())) {
                lessonCount++;
                if (l.getTitle() == null || l.getTitle().isBlank()) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Every lesson must have a title.");
                blockValidator.validateStoredForPublish(courseId, l.getId(), blockRepository.findByLessonIdOrderByOrderIndexAsc(l.getId()));
            }
        }
        if (lessonCount == 0) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "A course version must contain at least one lesson before publishing.");
        for (CourseVersion other : versionRepository.findByCourseIdOrderByVersionNumberDesc(courseId)) {
            if (!other.getId().equals(versionId) && other.getStatus() == VersionStatus.PUBLISHED) {
                other.setStatus(VersionStatus.ARCHIVED);
                versionRepository.save(other);
            }
        }
        version.setStatus(VersionStatus.PUBLISHED);
        version.setPublishedAt(Instant.now());
        version.setPublishedBy(actor.id());
        version = versionRepository.save(version);
        course.setCurrentVersionId(versionId);
        course.setStatus(CourseStatus.PUBLISHED);
        courseRepository.save(course);
        auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_VERSION_PUBLISHED", "COURSE_VERSION", versionId.toString(),
                Map.of("status", "DRAFT"), Map.of("status", "PUBLISHED", "versionNumber", version.getVersionNumber(), "lessonCount", lessonCount), null);
        // Notify groups that can already access this version: the owning group for group-scoped courses, and explicit assignments for shared courses.
        Set<UUID> recipientGroups = new LinkedHashSet<>();
        if (course.getScopeType() == CourseScope.GROUP && course.getGroupId() != null) recipientGroups.add(course.getGroupId());
        for (CourseGroupAssignment a : assignmentRepository.findByCourseId(courseId)) {
            if (a.getCourseVersionId().equals(versionId)) recipientGroups.add(a.getGroupId());
        }
        for (UUID gid : recipientGroups) publishCourseMaterialEvent(course, version, gid, "publish");
        return toVersionDto(version);
    }

    // ---- Assignments ----
    @Transactional
    public List<CourseAssignmentDto> assign(CurrentUser actor, UUID courseId, AssignCourseRequest req) {
        Course course = access.requireCanEditCourse(actor, access.requireCourse(courseId));
        if (course.getScopeType() != CourseScope.SHARED_CATALOG) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Group-scoped published courses are automatically available to their own group and cannot be assigned to other groups. Duplicate the course instead.");
        }
        if (course.getStatus() != CourseStatus.PUBLISHED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Publish the course before assigning it to groups.");
        CourseVersion version = req.versionId() == null
                ? versionRepository.findFirstByCourseIdAndStatusOrderByVersionNumberDesc(courseId, VersionStatus.PUBLISHED).orElseThrow(() -> ApiException.notFound("Published course version"))
                : access.requireVersionOfCourse(course, req.versionId());
        if (version.getStatus() != VersionStatus.PUBLISHED) throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Only published course versions can be assigned.");
        if (req.availableFrom() != null && req.availableUntil() != null && req.availableUntil().isBefore(req.availableFrom())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "availableUntil must not be before availableFrom.");
        }
        List<CourseAssignmentDto> result = new ArrayList<>();
        for (UUID groupId : new LinkedHashSet<>(req.groupIds())) {
            groupAccess.requireCanTeachGroup(actor, groupId);
            var group = groupAccess.requireActiveGroup(groupId);
            var existing = assignmentRepository.findByCourseVersionIdAndGroupId(version.getId(), groupId);
            CourseGroupAssignment a;
            if (existing.isPresent()) {
                a = existing.get();
                if (req.availableFrom() != null) a.setAvailableFrom(req.availableFrom());
                if (req.availableUntil() != null) a.setAvailableUntil(req.availableUntil());
                if (a.getAvailableFrom() != null && a.getAvailableUntil() != null && a.getAvailableUntil().isBefore(a.getAvailableFrom())) {
                    throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "availableUntil must not be before availableFrom.");
                }
                a = assignmentRepository.save(a);
            } else {
                a = new CourseGroupAssignment();
                a.setCourseId(courseId);
                a.setCourseVersionId(version.getId());
                a.setGroupId(groupId);
                a.setAssignedAt(Instant.now());
                a.setAssignedBy(actor.id());
                a.setAvailableFrom(req.availableFrom());
                a.setAvailableUntil(req.availableUntil());
                a = assignmentRepository.save(a);
                publishCourseMaterialEvent(course, version, groupId, "assign");
                auditService.record(actor.id(), actor.keycloakSubject(), "COURSE_ASSIGNED", "COURSE", courseId.toString(), null,
                        Map.of("groupId", groupId.toString(), "versionId", version.getId().toString(), "groupName", group.name()), null);
            }
            result.add(toAssignmentDto(a));
        }
        return result;
    }

    private void publishCourseMaterialEvent(Course course, CourseVersion version, UUID groupId, String action) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("courseId", course.getId().toString());
        payload.put("courseTitle", course.getTitle());
        payload.put("courseVersionId", version.getId().toString());
        payload.put("versionNumber", version.getVersionNumber());
        payload.put("groupId", groupId.toString());
        payload.put("action", action);
        outboxService.record("COURSE", course.getId().toString(), DomainEventType.COURSE_MATERIAL_PUBLISHED.name(), payload,
                "course-material:" + version.getId() + ":group:" + groupId + ":" + action);
    }

    @Transactional(readOnly = true)
    public List<CourseAssignmentDto> listAssignments(CurrentUser actor, UUID courseId) {
        Course course = access.requireCourse(courseId);
        boolean coordinator = course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId());
        if (!(actor.platformAdmin() || access.canEditCourse(actor, course) || coordinator)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only course editors or coordinators can view course assignments.");
        }
        return assignmentRepository.findByCourseId(courseId).stream().map(this::toAssignmentDto).toList();
    }

    // ---- Analytics ----
    @Transactional(readOnly = true)
    public CourseAnalyticsDto analytics(CurrentUser actor, UUID courseId) {
        Course course = access.requireCourse(courseId);
        boolean coordinator = course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId());
        if (!(actor.platformAdmin() || access.canEditCourse(actor, course) || coordinator)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only course editors or coordinators can view analytics.");
        }
        CourseVersion version = access.resolveReadableVersion(actor, course);
        List<UUID> lessonIds = new ArrayList<>();
        if (version != null) {
            for (CourseModule m : moduleRepository.findByCourseVersionIdOrderByOrderIndexAsc(version.getId())) {
                for (CourseLesson l : lessonRepository.findByCourseModuleIdOrderByOrderIndexAsc(m.getId())) lessonIds.add(l.getId());
            }
        }
        Set<UUID> enrolled = new LinkedHashSet<>();
        if (course.getScopeType() == CourseScope.GROUP && course.getGroupId() != null) {
            enrolled.addAll(groupAccess.activeStudentIds(course.getGroupId(), LocalDate.now()));
        } else {
            for (CourseGroupAssignment a : assignmentRepository.findByCourseId(courseId)) {
                if (a.availableOn(LocalDate.now())) enrolled.addAll(groupAccess.activeStudentIds(a.getGroupId(), LocalDate.now()));
            }
        }
        List<LessonProgress> progress = lessonIds.isEmpty() ? List.of() : progressRepository.findByLessonIdIn(lessonIds);
        List<LessonProgress> relevant = progress.stream().filter(p -> enrolled.isEmpty() || enrolled.contains(p.getUserId())).toList();
        int completed = (int) relevant.stream().filter(p -> p.getStatus() == LessonProgressStatus.COMPLETED).count();
        double avgProgress = relevant.isEmpty() ? 0.0 : relevant.stream().mapToInt(LessonProgress::getProgressPercent).average().orElse(0.0);
        List<QuizAttempt> attempts = attemptRepository.findByCourseId(courseId);
        double avgScore = attempts.isEmpty() ? 0.0 : attempts.stream().mapToDouble(a -> a.getMaxScore() == 0 ? 0 : (100.0 * a.getScore() / a.getMaxScore())).average().orElse(0.0);
        int assignments = 0;
        if (version != null) {
            assignments = assignmentRepository.findByCourseId(courseId).size();
        }
        return new CourseAnalyticsDto(courseId, enrolled.size(), lessonIds.size(), completed,
                Math.round(avgProgress * 100.0) / 100.0, attempts.size(), attempts.isEmpty() ? null : Math.round(avgScore * 100.0) / 100.0, assignments);
    }

    private Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored JSON is invalid", e); }
    }
    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize JSON", e); }
    }
}
