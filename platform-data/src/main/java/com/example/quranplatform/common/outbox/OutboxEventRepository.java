package com.example.quranplatform.common.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID>, JpaSpecificationExecutor<OutboxEvent> {
    Optional<OutboxEvent> findByIdempotencyKey(String idempotencyKey);
    long countByStatus(OutboxStatus status);

    @Query("select e from OutboxEvent e where e.status = :status and e.availableAt <= :now order by e.availableAt asc")
    List<OutboxEvent> findDue(@Param("status") OutboxStatus status, @Param("now") Instant now, Pageable pageable);
}
