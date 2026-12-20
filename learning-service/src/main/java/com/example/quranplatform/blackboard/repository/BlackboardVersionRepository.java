package com.example.quranplatform.blackboard.repository;

import com.example.quranplatform.blackboard.entity.BlackboardVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BlackboardVersionRepository extends JpaRepository<BlackboardVersion, UUID> {
    List<BlackboardVersion> findByPageIdOrderByVersionNumberDesc(UUID pageId);
    Optional<BlackboardVersion> findFirstByPageIdOrderByVersionNumberDesc(UUID pageId);
}
