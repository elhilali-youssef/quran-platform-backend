package com.example.quranplatform.blackboard.repository;

import com.example.quranplatform.blackboard.entity.Blackboard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BlackboardRepository extends JpaRepository<Blackboard, UUID> {
    List<Blackboard> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);
}
