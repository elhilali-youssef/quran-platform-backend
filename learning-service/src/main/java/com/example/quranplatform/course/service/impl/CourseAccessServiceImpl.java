package com.example.quranplatform.course.service.impl;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseGroupAssignment;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.CourseModule;
import com.example.quranplatform.course.entity.CourseScope;
import com.example.quranplatform.course.entity.CourseStatus;
import com.example.quranplatform.course.entity.CourseVersion;
import com.example.quranplatform.course.entity.VersionStatus;
import com.example.quranplatform.course.repository.CourseGroupAssignmentRepository;
import com.example.quranplatform.course.repository.CourseLessonRepository;
import com.example.quranplatform.course.repository.CourseModuleRepository;
import com.example.quranplatform.course.repository.CourseRepository;
import com.example.quranplatform.course.repository.CourseVersionRepository;
import com.example.quranplatform.course.service.CourseAccessService;
import com.example.quranplatform.access.client.AccessInternalClient;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CourseAccessServiceImpl implements CourseAccessService {
    private final CourseRepository courseRepository;
    private final CourseVersionRepository versionRepository;
    private final CourseModuleRepository moduleRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseGroupAssignmentRepository assignmentRepository;
    private final AccessInternalClient groupAccess;

    @Transactional(readOnly = true)
    public Course requireCourse(UUID courseId) {
        return courseRepository.findById(courseId).orElseThrow(() -> ApiException.notFound("Course"));
    }

    @Transactional(readOnly = true)
    public boolean canEditCourse(CurrentUser actor, Course course) {
        if (actor.platformAdmin()) return true;
        if (course.getScopeType() == CourseScope.GROUP) {
            return course.getGroupId() != null && groupAccess.canTeachGroup(actor, course.getGroupId());
        }
        return course.getOwnerId().equals(actor.id());
    }

    @Transactional(readOnly = true)
    public Course requireCanEditCourse(CurrentUser actor, Course course) {
        if (!canEditCourse(actor, course)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You are not allowed to edit this course.");
        }
        return course;
    }

    /** Returns the version a user should see for the course: latest published for students, current version for editors/coordinators. */
    @Transactional(readOnly = true)
    public CourseVersion resolveReadableVersion(CurrentUser actor, Course course) {
        if (actor.platformAdmin() || canEditCourse(actor, course) || (course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId()))) {
            if (course.getCurrentVersionId() != null) {
                return versionRepository.findById(course.getCurrentVersionId()).orElse(null);
            }
            return versionRepository.findFirstByCourseIdOrderByVersionNumberDesc(course.getId()).orElse(null);
        }
        if (course.getStatus() != CourseStatus.PUBLISHED) return null;
        if (course.getScopeType() == CourseScope.GROUP) {
            if (course.getGroupId() != null && groupAccess.isActiveStudentInGroup(actor.id(), course.getGroupId(), LocalDate.now())) {
                return versionRepository.findFirstByCourseIdAndStatusOrderByVersionNumberDesc(course.getId(), VersionStatus.PUBLISHED).orElse(null);
            }
            return null;
        }
        // Shared catalog: only when a published version is assigned to one of the student's active groups and within the availability window.
        List<UUID> groupIds = groupAccess.accessibleGroupIds(actor, LocalDate.now());
        if (groupIds.isEmpty()) return null;
        LocalDate today = LocalDate.now();
        for (CourseGroupAssignment a : assignmentRepository.findByCourseIdAndGroupIdIn(course.getId(), groupIds)) {
            if (a.availableOn(today)) {
                return versionRepository.findById(a.getCourseVersionId())
                        .filter(v -> v.getStatus() == VersionStatus.PUBLISHED).orElse(null);
            }
        }
        return null;
    }

    @Transactional(readOnly = true)
    public boolean canReadCourse(CurrentUser actor, Course course) {
        if (actor.platformAdmin() || canEditCourse(actor, course)) return true;
        if (course.getScopeType() == CourseScope.GROUP) {
            if (course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId())) return true;
            return resolveReadableVersion(actor, course) != null;
        }
        // Shared catalog: owner, admin, any active teacher (published catalog), or users with an assignment.
        if (course.getStatus() == CourseStatus.PUBLISHED && groupAccess.hasAnyActiveTeacherRole(actor.id(), LocalDate.now())) return true;
        return resolveReadableVersion(actor, course) != null;
    }

    @Transactional(readOnly = true)
    public Course requireCanReadCourse(CurrentUser actor, Course course) {
        if (!canReadCourse(actor, course)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this course.");
        }
        return course;
    }

    @Transactional(readOnly = true)
    public CourseVersion requireVersionOfCourse(Course course, UUID versionId) {
        CourseVersion v = versionRepository.findById(versionId).orElseThrow(() -> ApiException.notFound("Course version"));
        if (!v.getCourseId().equals(course.getId())) throw ApiException.notFound("Course version");
        return v;
    }

    @Transactional(readOnly = true)
    private Course requireCourseForLesson(CourseLesson lesson) {
        return requireCourse(lesson.getCourseId());
    }

    @Transactional(readOnly = true)
    public CourseVersion findVersionForLesson(CourseLesson lesson) {
        CourseModule module = moduleRepository.findById(lesson.getCourseModuleId()).orElseThrow(() -> ApiException.notFound("Lesson module"));
        return versionRepository.findById(module.getCourseVersionId()).orElseThrow(() -> ApiException.notFound("Course version"));
    }

    @Transactional(readOnly = true)
    public CourseLesson requireLesson(UUID lessonId) {
        return lessonRepository.findById(lessonId).orElseThrow(() -> ApiException.notFound("Lesson"));
    }

    /** Checks a user can read the lesson in the context of the course version they are allowed to see. */
    @Transactional(readOnly = true)
    public CourseLesson requireCanReadLesson(CurrentUser actor, UUID lessonId) {
        CourseLesson lesson = requireLesson(lessonId);
        Course course = requireCourse(lesson.getCourseId());
        CourseVersion lessonVersion = findVersionForLesson(lesson);
        if (actor.platformAdmin() || canEditCourse(actor, course) || (course.getGroupId() != null && groupAccess.canCoordinateGroup(actor, course.getGroupId()))) {
            return lesson;
        }
        if (course.getScopeType() == CourseScope.SHARED_CATALOG && course.getStatus() == CourseStatus.PUBLISHED && groupAccess.hasAnyActiveTeacherRole(actor.id(), LocalDate.now())) {
            if (lessonVersion.getStatus() == VersionStatus.PUBLISHED) return lesson;
        }
        CourseVersion readable = resolveReadableVersion(actor, course);
        if (readable == null || !readable.getId().equals(lessonVersion.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this lesson version.");
        }
        return lesson;
    }

    @Transactional(readOnly = true)
    public CourseLesson requireCanEditLesson(CurrentUser actor, UUID lessonId) {
        CourseLesson lesson = requireLesson(lessonId);
        Course course = requireCourse(lesson.getCourseId());
        requireCanEditCourse(actor, course);
        if (course.getStatus() == CourseStatus.ARCHIVED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived courses cannot be edited.");
        }
        CourseVersion v = findVersionForLesson(lesson);
        if (v.getStatus() == VersionStatus.PUBLISHED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Published course versions are immutable. Create a new draft version before editing.");
        }
        return lesson;
    }

    /** Groups from which a student can access this course (currently active memberships with valid assignment windows). */
    @Transactional(readOnly = true)
    private List<UUID> accessibleGroupIdsForCourse(CurrentUser actor, Course course) {
        if (course.getScopeType() == CourseScope.GROUP && course.getGroupId() != null) {
            return groupAccess.isActiveStudentInGroup(actor.id(), course.getGroupId(), LocalDate.now()) ? List.of(course.getGroupId()) : List.of();
        }
        List<UUID> activeGroups = groupAccess.accessibleGroupIds(actor, LocalDate.now());
        if (activeGroups.isEmpty()) return List.of();
        LocalDate today = LocalDate.now();
        return assignmentRepository.findByCourseIdAndGroupIdIn(course.getId(), activeGroups).stream()
                .filter(a -> a.availableOn(today)).map(CourseGroupAssignment::getGroupId).distinct().toList();
    }
}
