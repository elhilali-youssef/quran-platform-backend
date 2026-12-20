package com.example.quranplatform.common.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID>, JpaSpecificationExecutor<AuditEvent> {
    Page<AuditEvent> findByCreatedAtBetween(Instant from, Instant to, Pageable pageable);
    long countByCreatedAtBetween(Instant from, Instant to);
}
