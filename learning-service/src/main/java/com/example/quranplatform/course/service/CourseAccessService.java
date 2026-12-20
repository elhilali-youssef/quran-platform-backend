package com.example.quranplatform.course.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.entity.Course;
import com.example.quranplatform.course.entity.CourseLesson;
import com.example.quranplatform.course.entity.CourseVersion;

import java.util.UUID;

public interface CourseAccessService {
    Course requireCourse(UUID courseId);
    boolean canEditCourse(CurrentUser actor, Course course);
    Course requireCanEditCourse(CurrentUser actor, Course course);
    CourseVersion resolveReadableVersion(CurrentUser actor, Course course);
    boolean canReadCourse(CurrentUser actor, Course course);
    Course requireCanReadCourse(CurrentUser actor, Course course);
    CourseVersion requireVersionOfCourse(Course course, UUID versionId);
    CourseVersion findVersionForLesson(CourseLesson lesson);
    CourseLesson requireLesson(UUID lessonId);
    CourseLesson requireCanReadLesson(CurrentUser actor, UUID lessonId);
    CourseLesson requireCanEditLesson(CurrentUser actor, UUID lessonId);
}
