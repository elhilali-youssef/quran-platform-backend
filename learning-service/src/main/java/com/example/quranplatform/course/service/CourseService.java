package com.example.quranplatform.course.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.AssignCourseRequest;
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

import java.util.List;
import java.util.UUID;

public interface CourseService {
    List<CourseSummaryDto> listForGroup(CurrentUser actor, UUID groupId, boolean includeUnpublished);
    CourseDetailDto getCourse(CurrentUser actor, UUID courseId);
    CourseDetailDto createGroupCourse(CurrentUser actor, UUID groupId, CreateGroupCourseRequest req);
    CourseDetailDto createFromTemplate(CurrentUser actor, FromTemplateRequest req);
    CourseSummaryDto updateCourse(CurrentUser actor, UUID courseId, UpdateCourseRequest req);
    CourseDetailDto duplicate(CurrentUser actor, UUID sourceCourseId, DuplicateCourseRequest req);
    CourseDetailDto createNewDraftVersion(CurrentUser actor, UUID courseId);
    ModuleDto addModule(CurrentUser actor, UUID courseId, CreateModuleRequest req);
    ModuleDto renameModule(CurrentUser actor, UUID moduleId, PatchModuleRequest req);
    void deleteModule(CurrentUser actor, UUID moduleId);
    LessonSummaryDto addLesson(CurrentUser actor, UUID moduleId, CreateLessonRequest req);
    LessonSummaryDto patchLesson(CurrentUser actor, UUID lessonId, PatchLessonRequest req);
    void deleteLesson(CurrentUser actor, UUID lessonId);
    List<CourseVersionDto> listVersions(CurrentUser actor, UUID courseId);
    CourseVersionDto publishCurrent(CurrentUser actor, UUID courseId);
    CourseVersionDto publishVersion(CurrentUser actor, UUID courseId, UUID versionId);
    List<CourseAssignmentDto> assign(CurrentUser actor, UUID courseId, AssignCourseRequest req);
    List<CourseAssignmentDto> listAssignments(CurrentUser actor, UUID courseId);
    CourseAnalyticsDto analytics(CurrentUser actor, UUID courseId);
}
