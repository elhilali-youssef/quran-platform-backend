package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.CourseVersion;
import com.example.quranplatform.course.entity.VersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseVersionRepository extends JpaRepository<CourseVersion, UUID> {
    List<CourseVersion> findByCourseIdOrderByVersionNumberDesc(UUID courseId);
    Optional<CourseVersion> findFirstByCourseIdOrderByVersionNumberDesc(UUID courseId);
    Optional<CourseVersion> findFirstByCourseIdAndStatusOrderByVersionNumberDesc(UUID courseId, VersionStatus status);
}
