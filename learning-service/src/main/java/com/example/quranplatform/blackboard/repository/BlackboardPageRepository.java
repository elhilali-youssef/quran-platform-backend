package com.example.quranplatform.blackboard.repository;

import com.example.quranplatform.blackboard.entity.BlackboardPage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BlackboardPageRepository extends JpaRepository<BlackboardPage, UUID> {
    List<BlackboardPage> findByBoardIdOrderByOrderIndexAsc(UUID boardId);
}
