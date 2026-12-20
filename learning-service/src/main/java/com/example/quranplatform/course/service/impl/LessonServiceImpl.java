package com.example.quranplatform.course.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.BlockDto;
import com.example.quranplatform.course.dto.BlockInput;
import com.example.quranplatform.course.dto.BookmarkDto;
import com.example.quranplatform.course.dto.BookmarkRequest;
import com.example.quranplatform.course.dto.LessonDetailDto;
import com.example.quranplatform.course.dto.NoteDto;
import com.example.quranplatform.course.dto.NoteRequest;
import com.example.quranplatform.course.dto.ProgressDto;
import com.example.quranplatform.course.dto.ProgressRequest;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.CourseStatus;
import com.example.quranplatform.course.entity.CourseVersion;
import com.example.quranplatform.course.entity.LessonBlock;
import com.example.quranplatform.course.entity.LessonBookmark;
import com.example.quranplatform.course.entity.LessonProgress;
import com.example.quranplatform.course.entity.LessonProgressStatus;
import com.example.quranplatform.course.entity.NoteVisibility;
import com.example.quranplatform.course.entity.Quiz;
import com.example.quranplatform.course.entity.StudentLessonNote;
import com.example.quranplatform.course.entity.VersionStatus;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.course.repository.CourseModuleRepository;
import com.example.quranplatform.course.repository.CourseVersionRepository;
import com.example.quranplatform.course.repository.LessonBlockRepository;
import com.example.quranplatform.course.repository.LessonBookmarkRepository;
import com.example.quranplatform.course.repository.LessonProgressRepository;
import com.example.quranplatform.course.repository.QuizRepository;
import com.example.quranplatform.course.repository.StudentLessonNoteRepository;
import com.example.quranplatform.course.service.CourseAccessService;
import com.example.quranplatform.course.service.LessonBlockValidator;
import com.example.quranplatform.course.service.LessonService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LessonServiceImpl implements LessonService {
    private final CourseAccessService access;
    private final CourseLessonRepository lessonRepository;
    private final LessonBlockRepository blockRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseVersionRepository versionRepository;
    private final LessonProgressRepository progressRepository;
    private final LessonBookmarkRepository bookmarkRepository;
    private final StudentLessonNoteRepository noteRepository;
    private final QuizRepository quizRepository;
    private final LessonBlockValidator validator;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public LessonDetailDto getLesson(CurrentUser actor, UUID lessonId) {
        CourseLesson lesson = access.requireCanReadLesson(actor, lessonId);
        Course course = access.requireCourse(lesson.getCourseId());
        CourseVersion version = access.findVersionForLesson(lesson);
        boolean canEdit = access.canEditCourse(actor, course) && version.getStatus() == VersionStatus.DRAFT && course.getStatus() != CourseStatus.ARCHIVED;
        List<BlockDto> blocks = blockRepository.findByLessonIdOrderByOrderIndexAsc(lessonId).stream()
                .map(b -> new BlockDto(b.getId(), b.getOrderIndex(), b.getType(), b.getSchemaVersion(), fromJsonMap(b.getContentJson()),
                        b.getSettingsJson() == null ? null : fromJsonMap(b.getSettingsJson())))
                .toList();
        List<String> objectives = lesson.getObjectivesJson() == null ? List.of() : fromJsonList(lesson.getObjectivesJson());
        UUID quizId = quizRepository.findByLessonId(lessonId).map(Quiz::getId).orElse(null);
        return new LessonDetailDto(lesson.getId(), lesson.getCourseId(), lesson.getCourseModuleId(), version.getId(), version.getStatus().name(),
                lesson.getTitle(), lesson.getDurationMinutes(), objectives, lesson.getOrderIndex(), lesson.getContentVersion(), blocks, quizId, canEdit);
    }

    @Transactional
    public LessonDetailDto replaceBlocks(CurrentUser actor, UUID lessonId, Long expectedVersion, List<BlockInput> blocks) {
        CourseLesson lesson = access.requireCanEditLesson(actor, lessonId);
        if (expectedVersion == null) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "expectedVersion is required (body expectedVersion or If-Match header).");
        if (expectedVersion != lesson.getContentVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.STALE_VERSION,
                    "The lesson blocks were modified by another request. Current contentVersion is " + lesson.getContentVersion() + ".");
        }
        List<LessonBlockValidator.ValidatedBlock> validated = validator.validateAll(actor, lesson.getCourseId(), lessonId, blocks);
        long beforeVersion = lesson.getContentVersion();
        blockRepository.deleteByLessonId(lessonId);
        blockRepository.flush();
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
        lesson.setContentVersion(lesson.getContentVersion() + 1);
        lessonRepository.save(lesson);
        auditService.record(actor.id(), actor.keycloakSubject(), "LESSON_BLOCKS_REPLACED", "COURSE_LESSON", lessonId.toString(),
                Map.of("contentVersion", beforeVersion, "blockCount", blocks.size()),
                Map.of("contentVersion", lesson.getContentVersion(), "blockCount", validated.size()), null);
        return getLesson(actor, lessonId);
    }

    @Transactional
    public ProgressDto saveProgress(CurrentUser actor, UUID lessonId, ProgressRequest req) {
        CourseLesson lesson = access.requireCanReadLesson(actor, lessonId);
        LessonProgress p = progressRepository.findByUserIdAndLessonId(actor.id(), lessonId).orElseGet(() -> {
            LessonProgress np = new LessonProgress();
            np.setUserId(actor.id());
            np.setLessonId(lessonId);
            np.setCourseId(lesson.getCourseId());
            return np;
        });
        int percent = req.progressPercent();
        String requested = req.status() == null ? null : req.status().trim().toUpperCase();
        LessonProgressStatus status;
        if (requested != null && !java.util.Set.of("NOT_STARTED", "IN_PROGRESS", "COMPLETED").contains(requested)) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "status must be NOT_STARTED, IN_PROGRESS or COMPLETED.");
        }
        if ("COMPLETED".equals(requested) || percent >= 100) {
            status = LessonProgressStatus.COMPLETED;
            percent = 100;
        } else if (percent == 0 && ("NOT_STARTED".equals(requested) || req.lastLocation() == null)) {
            status = LessonProgressStatus.NOT_STARTED;
        } else {
            status = LessonProgressStatus.IN_PROGRESS;
        }
        p.setProgressPercent(percent);
        p.setStatus(status);
        if (req.lastLocation() != null) p.setLastLocationJson(toJson(req.lastLocation()));
        Instant now = Instant.now();
        if (status != LessonProgressStatus.NOT_STARTED && p.getStartedAt() == null) p.setStartedAt(now);
        if (status == LessonProgressStatus.COMPLETED) p.setCompletedAt(p.getCompletedAt() == null ? now : p.getCompletedAt());
        else p.setCompletedAt(null);
        p = progressRepository.save(p);
        return toProgressDto(p);
    }

    @Transactional(readOnly = true)
    public ProgressDto getProgress(CurrentUser actor, UUID lessonId) {
        access.requireCanReadLesson(actor, lessonId);
        return progressRepository.findByUserIdAndLessonId(actor.id(), lessonId).map(this::toProgressDto).orElse(null);
    }

    @Transactional
    public BookmarkDto addBookmark(CurrentUser actor, UUID lessonId, BookmarkRequest req) {
        access.requireCanReadLesson(actor, lessonId);
        if (req.blockId() != null) {
            LessonBlock b = blockRepository.findById(req.blockId()).orElseThrow(() -> ApiException.notFound("Lesson block"));
            if (!b.getLessonId().equals(lessonId)) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Block does not belong to this lesson.");
        }
        LessonBookmark bm = new LessonBookmark();
        bm.setUserId(actor.id());
        bm.setLessonId(lessonId);
        bm.setBlockId(req.blockId());
        bm.setLabel(req.label());
        if (req.lastLocation() != null) bm.setLastLocationJson(toJson(req.lastLocation()));
        bm = bookmarkRepository.save(bm);
        return toBookmarkDto(bm);
    }

    @Transactional(readOnly = true)
    public List<BookmarkDto> listBookmarks(CurrentUser actor, UUID lessonId) {
        access.requireCanReadLesson(actor, lessonId);
        return bookmarkRepository.findByUserIdAndLessonIdOrderByCreatedAtDesc(actor.id(), lessonId).stream().map(this::toBookmarkDto).toList();
    }

    @Transactional
    public void deleteBookmark(CurrentUser actor, UUID bookmarkId) {
        LessonBookmark bm = bookmarkRepository.findById(bookmarkId).orElseThrow(() -> ApiException.notFound("Bookmark"));
        if (!bm.getUserId().equals(actor.id())) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Only the owner can delete this bookmark.");
        bookmarkRepository.delete(bm);
    }

    @Transactional
    public NoteDto addNote(CurrentUser actor, UUID lessonId, NoteRequest req) {
        access.requireCanReadLesson(actor, lessonId);
        NoteVisibility visibility = NoteVisibility.PRIVATE;
        if (req.visibility() != null && !req.visibility().isBlank() && !"PRIVATE".equalsIgnoreCase(req.visibility())) {
            throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Only PRIVATE notes are supported in the MVP.");
        }
        StudentLessonNote note = new StudentLessonNote();
        note.setUserId(actor.id());
        note.setLessonId(lessonId);
        note.setNoteText(req.noteText().trim());
        note.setVisibility(visibility);
        note = noteRepository.save(note);
        return toNoteDto(note);
    }

    @Transactional(readOnly = true)
    public List<NoteDto> listNotes(CurrentUser actor, UUID lessonId) {
        access.requireCanReadLesson(actor, lessonId);
        return noteRepository.findByUserIdAndLessonIdOrderByCreatedAtDesc(actor.id(), lessonId).stream().map(this::toNoteDto).toList();
    }

    @Transactional
    public void deleteNote(CurrentUser actor, UUID noteId) {
        StudentLessonNote note = noteRepository.findById(noteId).orElseThrow(() -> ApiException.notFound("Note"));
        if (!note.getUserId().equals(actor.id())) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Only the owner can delete this note.");
        noteRepository.delete(note);
    }

    private ProgressDto toProgressDto(LessonProgress p) {
        return new ProgressDto(p.getId(), p.getLessonId(), p.getCourseId(), p.getStatus().name(), p.getProgressPercent(),
                p.getLastLocationJson() == null ? null : fromJsonMap(p.getLastLocationJson()), p.getStartedAt(), p.getCompletedAt(), p.getUpdatedAt());
    }
    private BookmarkDto toBookmarkDto(LessonBookmark b) {
        return new BookmarkDto(b.getId(), b.getLessonId(), b.getBlockId(), b.getLabel(), b.getLastLocationJson() == null ? null : fromJsonMap(b.getLastLocationJson()), b.getCreatedAt());
    }
    private NoteDto toNoteDto(StudentLessonNote n) {
        return new NoteDto(n.getId(), n.getLessonId(), n.getNoteText(), n.getVisibility().name(), n.getCreatedAt(), n.getUpdatedAt());
    }
    private Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored JSON is invalid", e); }
    }
    private List<String> fromJsonList(String json) {
        try { return objectMapper.readValue(json, new TypeReference<List<String>>() {}); }
        catch (Exception e) { return List.of(); }
    }
    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Unable to serialize JSON", e); }
    }
}
