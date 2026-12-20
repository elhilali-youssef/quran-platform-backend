package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.CourseExportJob;
import com.example.quranplatform.course.entity.ExportJobStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseExportJobRepository extends JpaRepository<CourseExportJob, UUID> {
    List<CourseExportJob> findByCourseIdOrderByCreatedAtDesc(UUID courseId);

    @Query("select j from CourseExportJob j where j.status = :status order by j.createdAt asc")
    List<CourseExportJob> findPending(@Param("status") ExportJobStatus status, Pageable pageable);

    Optional<CourseExportJob> findByRequestedByAndIdempotencyKey(UUID requestedBy, String idempotencyKey);
}
