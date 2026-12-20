package com.example.quranplatform.course.dto;

import java.util.UUID;

public record CourseAnalyticsDto(UUID courseId, int enrolledStudents, int lessonCount, int completedLessonRecords,
                                 double averageProgressPercent, int quizAttempts, Double averageQuizScorePercent,
                                 int assignmentsCount) {}
