package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.CourseModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CourseModuleRepository extends JpaRepository<CourseModule, UUID> {
    List<CourseModule> findByCourseVersionIdOrderByOrderIndexAsc(UUID courseVersionId);
    void deleteByCourseVersionId(UUID courseVersionId);
}
