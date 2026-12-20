package com.example.quranplatform.group.repository;

import com.example.quranplatform.group.entity.SubstituteTeacherAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface SubstituteTeacherAssignmentRepository extends JpaRepository<SubstituteTeacherAssignment, UUID> {
    List<SubstituteTeacherAssignment> findByGroupIdOrderByCreatedAtAsc(UUID groupId);

    @Query("""
      select count(s) > 0 from SubstituteTeacherAssignment s
      where s.groupId = :groupId and s.userId = :userId and s.validFrom <= :date and s.validUntil >= :date
      """)
    boolean existsActive(@Param("groupId") UUID groupId, @Param("userId") UUID userId, @Param("date") LocalDate date);

    @Query("""
      select distinct s.groupId from SubstituteTeacherAssignment s
      where s.userId = :userId and s.validFrom <= :date and s.validUntil >= :date
      """)
    List<UUID> findActiveGroupIds(@Param("userId") UUID userId, @Param("date") LocalDate date);
}
