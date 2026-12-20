package com.example.quranplatform.resource.repository;

import com.example.quranplatform.resource.entity.Resource;
import com.example.quranplatform.resource.entity.ResourcePurpose;
import com.example.quranplatform.resource.entity.ResourceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ResourceRepository extends JpaRepository<Resource, UUID> {
    List<Resource> findByGroupIdAndPurposeAndStatusOrderByCreatedAtDesc(UUID groupId, ResourcePurpose purpose, ResourceStatus status);
    List<Resource> findByGroupIdAndStatusOrderByCreatedAtDesc(UUID groupId, ResourceStatus status);

    @Query("select r from Resource r where r.status = :status and r.uploadExpiresAt < :cutoff")
    List<Resource> findExpired(@Param("status") ResourceStatus status, @Param("cutoff") Instant cutoff);

    @Query("select r from Resource r where r.status = :status and (r.uploadConfirmedAt is null or r.uploadConfirmedAt < :cutoff)")
    List<Resource> findStuck(@Param("status") ResourceStatus status, @Param("cutoff") Instant cutoff);
    long countByStatus(ResourceStatus status);
}
