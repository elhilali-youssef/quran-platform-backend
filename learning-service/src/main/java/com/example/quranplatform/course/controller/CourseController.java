package com.example.quranplatform.course.controller;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.course.dto.AssignCourseRequest;
import com.example.quranplatform.course.dto.AttemptDto;
import com.example.quranplatform.course.dto.BookmarkDto;
import com.example.quranplatform.course.dto.BookmarkRequest;
import com.example.quranplatform.course.dto.CourseAnalyticsDto;
import com.example.quranplatform.course.dto.CourseAssignmentDto;
import com.example.quranplatform.course.dto.CourseDetailDto;
import com.example.quranplatform.course.dto.CourseSummaryDto;
import com.example.quranplatform.course.dto.CourseVersionDto;
import com.example.quranplatform.course.dto.CreateExportRequest;
import com.example.quranplatform.course.dto.CreateGroupCourseRequest;
import com.example.quranplatform.course.dto.CreateLessonRequest;
import com.example.quranplatform.course.dto.CreateModuleRequest;
import com.example.quranplatform.course.dto.DuplicateCourseRequest;
import com.example.quranplatform.course.dto.ExportDownloadDto;
import com.example.quranplatform.course.dto.ExportJobDto;
import com.example.quranplatform.course.dto.FromTemplateRequest;
import com.example.quranplatform.course.dto.LessonDetailDto;
import com.example.quranplatform.course.dto.LessonSummaryDto;
import com.example.quranplatform.course.dto.ModuleDto;
import com.example.quranplatform.course.dto.NoteDto;
import com.example.quranplatform.course.dto.NoteRequest;
import com.example.quranplatform.course.dto.PatchLessonRequest;
import com.example.quranplatform.course.dto.PatchModuleRequest;
import com.example.quranplatform.course.dto.ProgressDto;
import com.example.quranplatform.course.dto.ProgressRequest;
import com.example.quranplatform.course.dto.QuizDto;
import com.example.quranplatform.course.dto.ReplaceBlocksRequest;
import com.example.quranplatform.course.dto.ReviewAttemptRequest;
import com.example.quranplatform.course.dto.SaveQuizRequest;
import com.example.quranplatform.course.dto.SubmitAttemptRequest;
import com.example.quranplatform.course.dto.UpdateCourseRequest;
import com.example.quranplatform.course.service.CourseExportService;
import com.example.quranplatform.course.service.CourseService;
import com.example.quranplatform.course.service.LessonService;
import com.example.quranplatform.course.service.QuizService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Courses & lessons")
public class CourseController {
    private final CourseService courseService;
    private final LessonService lessonService;
    private final QuizService quizService;
    private final CourseExportService exportService;
    private final CurrentUserService currentUserService;

    // ---- Group courses ----
    @PostMapping("/groups/{groupId}/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseDetailDto createGroupCourse(@PathVariable UUID groupId,
                                                           @Valid @RequestBody CreateGroupCourseRequest request) {
        return courseService.createGroupCourse(currentUserService.requireCurrentUser(), groupId, request);
    }

    @GetMapping("/groups/{groupId}/courses")
    public List<CourseSummaryDto> listGroupCourses(@PathVariable UUID groupId,
                                                                 @RequestParam(defaultValue = "false") boolean includeUnpublished) {
        return courseService.listForGroup(currentUserService.requireCurrentUser(), groupId, includeUnpublished);
    }

    @PostMapping("/courses/from-template")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseDetailDto createFromTemplate(@Valid @RequestBody FromTemplateRequest request) {
        return courseService.createFromTemplate(currentUserService.requireCurrentUser(), request);
    }

    @GetMapping("/courses/{courseId}")
    public CourseDetailDto getCourse(@PathVariable UUID courseId) {
        return courseService.getCourse(currentUserService.requireCurrentUser(), courseId);
    }

    @PatchMapping("/courses/{courseId}")
    public CourseSummaryDto updateCourse(@PathVariable UUID courseId,
                                                       @Valid @RequestBody UpdateCourseRequest request) {
        return courseService.updateCourse(currentUserService.requireCurrentUser(), courseId, request);
    }

    @PostMapping("/courses/{courseId}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseDetailDto duplicateCourse(@PathVariable UUID courseId,
                                                         @Valid @RequestBody DuplicateCourseRequest request) {
        return courseService.duplicate(currentUserService.requireCurrentUser(), courseId, request);
    }

    @PostMapping("/courses/{courseId}/publish")
    public CourseVersionDto publishCurrent(@PathVariable UUID courseId) {
        return courseService.publishCurrent(currentUserService.requireCurrentUser(), courseId);
    }

    @GetMapping("/courses/{courseId}/versions")
    public List<CourseVersionDto> listVersions(@PathVariable UUID courseId) {
        return courseService.listVersions(currentUserService.requireCurrentUser(), courseId);
    }

    @PostMapping("/courses/{courseId}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseDetailDto createDraftVersion(@PathVariable UUID courseId) {
        return courseService.createNewDraftVersion(currentUserService.requireCurrentUser(), courseId);
    }

    @PostMapping("/courses/{courseId}/versions/{versionId}/publish")
    public CourseVersionDto publishVersion(@PathVariable UUID courseId, @PathVariable UUID versionId) {
        return courseService.publishVersion(currentUserService.requireCurrentUser(), courseId, versionId);
    }

    @PostMapping("/courses/{courseId}/assignments")
    public List<CourseAssignmentDto> assignCourse(@PathVariable UUID courseId,
                                                          @Valid @RequestBody AssignCourseRequest request) {
        return courseService.assign(currentUserService.requireCurrentUser(), courseId, request);
    }

    @GetMapping("/courses/{courseId}/assignments")
    public List<CourseAssignmentDto> listAssignments(@PathVariable UUID courseId) {
        return courseService.listAssignments(currentUserService.requireCurrentUser(), courseId);
    }

    @GetMapping("/courses/{courseId}/analytics")
    public CourseAnalyticsDto analytics(@PathVariable UUID courseId) {
        return courseService.analytics(currentUserService.requireCurrentUser(), courseId);
    }

    // ---- Modules and lessons ----
    @PostMapping("/courses/{courseId}/modules")
    @ResponseStatus(HttpStatus.CREATED)
    public ModuleDto addModule(@PathVariable UUID courseId,
                                             @Valid @RequestBody CreateModuleRequest request) {
        return courseService.addModule(currentUserService.requireCurrentUser(), courseId, request);
    }

    @PatchMapping("/course-modules/{moduleId}")
    public ModuleDto renameModule(@PathVariable UUID moduleId,
                                                @Valid @RequestBody PatchModuleRequest request) {
        return courseService.renameModule(currentUserService.requireCurrentUser(), moduleId, request);
    }

    @DeleteMapping("/course-modules/{moduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(@PathVariable UUID moduleId) {
        courseService.deleteModule(currentUserService.requireCurrentUser(), moduleId);
    }

    @PostMapping("/course-modules/{moduleId}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    public LessonSummaryDto addLesson(@PathVariable UUID moduleId,
                                                    @Valid @RequestBody CreateLessonRequest request) {
        return courseService.addLesson(currentUserService.requireCurrentUser(), moduleId, request);
    }

    @PatchMapping("/lessons/{lessonId}")
    public LessonSummaryDto patchLesson(@PathVariable UUID lessonId,
                                                      @Valid @RequestBody PatchLessonRequest request) {
        return courseService.patchLesson(currentUserService.requireCurrentUser(), lessonId, request);
    }

    @DeleteMapping("/lessons/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(@PathVariable UUID lessonId) {
        courseService.deleteLesson(currentUserService.requireCurrentUser(), lessonId);
    }

    @GetMapping("/courses/{courseId}/lessons/{lessonId}")
    public LessonDetailDto getLesson(@PathVariable UUID courseId, @PathVariable UUID lessonId) {
        var lesson = lessonService.getLesson(currentUserService.requireCurrentUser(), lessonId);
        if (!lesson.courseId().equals(courseId)) throw ApiException.notFound("Lesson");
        return lesson;
    }

    @PutMapping("/lessons/{lessonId}/blocks")
    public ResponseEntity<LessonDetailDto> replaceBlocks(
            @PathVariable UUID lessonId,
            @RequestBody @Valid ReplaceBlocksRequest request,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        Long expected = request.expectedVersion();
        if (expected == null && ifMatch != null && !ifMatch.isBlank()) {
            String raw = ifMatch.trim();
            if (raw.startsWith("W/")) raw = raw.substring(2);
            if (raw.startsWith("\"") && raw.endsWith("\"") && raw.length() >= 2) raw = raw.substring(1, raw.length() - 1);
            try { expected = Long.parseLong(raw); }
            catch (NumberFormatException e) { throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "If-Match must be a quoted lesson contentVersion number."); }
        }
        LessonDetailDto updated = lessonService.replaceBlocks(currentUserService.requireCurrentUser(), lessonId, expected, request.blocks());
        return ResponseEntity.ok().eTag("\"" + updated.contentVersion() + "\"").body(updated);
    }

    // ---- Progress, bookmarks, notes ----
    @PostMapping("/lessons/{lessonId}/progress")
    public ProgressDto saveProgress(@PathVariable UUID lessonId,
                                                  @Valid @RequestBody ProgressRequest request) {
        return lessonService.saveProgress(currentUserService.requireCurrentUser(), lessonId, request);
    }

    @GetMapping("/lessons/{lessonId}/progress")
    public ProgressDto getProgress(@PathVariable UUID lessonId) {
        return lessonService.getProgress(currentUserService.requireCurrentUser(), lessonId);
    }

    @PostMapping("/lessons/{lessonId}/bookmarks")
    @ResponseStatus(HttpStatus.CREATED)
    public BookmarkDto addBookmark(@PathVariable UUID lessonId,
                                                 @Valid @RequestBody BookmarkRequest request) {
        return lessonService.addBookmark(currentUserService.requireCurrentUser(), lessonId, request);
    }

    @GetMapping("/lessons/{lessonId}/bookmarks")
    public List<BookmarkDto> listBookmarks(@PathVariable UUID lessonId) {
        return lessonService.listBookmarks(currentUserService.requireCurrentUser(), lessonId);
    }

    @DeleteMapping("/lesson-bookmarks/{bookmarkId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBookmark(@PathVariable UUID bookmarkId) {
        lessonService.deleteBookmark(currentUserService.requireCurrentUser(), bookmarkId);
    }

    @PostMapping("/lessons/{lessonId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteDto addNote(@PathVariable UUID lessonId,
                                         @Valid @RequestBody NoteRequest request) {
        return lessonService.addNote(currentUserService.requireCurrentUser(), lessonId, request);
    }

    @GetMapping("/lessons/{lessonId}/notes")
    public List<NoteDto> listNotes(@PathVariable UUID lessonId) {
        return lessonService.listNotes(currentUserService.requireCurrentUser(), lessonId);
    }

    @DeleteMapping("/lesson-notes/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNote(@PathVariable UUID noteId) {
        lessonService.deleteNote(currentUserService.requireCurrentUser(), noteId);
    }

    // ---- Quizzes ----
    @PutMapping("/lessons/{lessonId}/quiz")
    public QuizDto saveQuiz(@PathVariable UUID lessonId, @Valid @RequestBody SaveQuizRequest request) {
        return quizService.saveQuiz(currentUserService.requireCurrentUser(), lessonId, request);
    }

    @GetMapping("/lessons/{lessonId}/quiz")
    public QuizDto getQuiz(@PathVariable UUID lessonId) {
        return quizService.getQuiz(currentUserService.requireCurrentUser(), lessonId);
    }

    @PostMapping("/lessons/{lessonId}/quiz-attempts")
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptDto submitAttempt(@PathVariable UUID lessonId,
                                                @Valid @RequestBody SubmitAttemptRequest request) {
        return quizService.submitAttempt(currentUserService.requireCurrentUser(), lessonId, request);
    }

    @GetMapping("/lessons/{lessonId}/quiz-attempts")
    public List<AttemptDto> listAttempts(@PathVariable UUID lessonId) {
        return quizService.listAttempts(currentUserService.requireCurrentUser(), lessonId);
    }

    @GetMapping("/quiz-attempts/{attemptId}")
    public AttemptDto getAttempt(@PathVariable UUID attemptId) {
        return quizService.getAttempt(currentUserService.requireCurrentUser(), attemptId);
    }

    @PostMapping("/quiz-attempts/{attemptId}/review")
    public AttemptDto reviewAttempt(@PathVariable UUID attemptId,
                                                @Valid @RequestBody ReviewAttemptRequest request) {
        return quizService.reviewAttempt(currentUserService.requireCurrentUser(), attemptId, request);
    }

    // ---- Exports ----
    @PostMapping("/courses/{courseId}/exports")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ExportJobDto createExport(@PathVariable UUID courseId,
                                                         @Valid @RequestBody CreateExportRequest request) {
        return exportService.createExport(currentUserService.requireCurrentUser(), courseId, request);
    }

    @GetMapping("/courses/{courseId}/exports")
    public List<ExportJobDto> listExports(@PathVariable UUID courseId) {
        return exportService.listJobs(currentUserService.requireCurrentUser(), courseId);
    }

    @GetMapping("/course-exports/{jobId}")
    public ExportJobDto getExport(@PathVariable UUID jobId) {
        return exportService.getJob(currentUserService.requireCurrentUser(), jobId);
    }

    @GetMapping("/course-exports/{jobId}/download")
    public ExportDownloadDto downloadExport(@PathVariable UUID jobId) {
        return exportService.download(currentUserService.requireCurrentUser(), jobId);
    }
}
