package com.example.quranplatform.session.repository;

import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SessionRepository extends JpaRepository<Session, UUID>, JpaSpecificationExecutor<Session> {
    Optional<Session> findByGenerationKey(String generationKey);
    boolean existsByGenerationKey(String generationKey);

    @Query("""
      select s from Session s
      where s.groupId in :groupIds and s.scheduledStartAt >= :from and s.scheduledStartAt <= :to
        and s.status in :statuses
      order by s.scheduledStartAt asc
      """)
    List<Session> findInWindow(@Param("groupIds") Collection<UUID> groupIds, @Param("from") Instant from, @Param("to") Instant to,
                               @Param("statuses") Collection<SessionStatus> statuses, Pageable pageable);

    @Query("""
      select s from Session s
      where s.groupId in :groupIds and s.scheduledStartAt >= :from
        and s.status in :statuses
      order by s.scheduledStartAt asc
      """)
    List<Session> findUpcoming(@Param("groupIds") Collection<UUID> groupIds, @Param("from") Instant from,
                               @Param("statuses") Collection<SessionStatus> statuses, Pageable pageable);

    @Query("""
      select s from Session s
      where s.status in :statuses and s.scheduledStartAt >= :from and s.scheduledStartAt <= :to
      order by s.scheduledStartAt asc
      """)
    List<Session> findDueReminders(@Param("statuses") Collection<SessionStatus> statuses,
                                   @Param("from") Instant from, @Param("to") Instant to);

    @Query("select s from Session s where s.groupId = :groupId and s.status <> 'CANCELLED' order by s.scheduledStartAt desc")
    List<Session> findNonCancelledByGroup(@Param("groupId") UUID groupId);

    @Query("""
      select s from Session s
      where s.groupId = :groupId and s.scheduledStartAt >= :from and s.scheduledStartAt <= :to
      order by s.scheduledStartAt asc
      """)
    List<Session> findByGroupIdAndScheduledStartAtBetweenOrderByScheduledStartAtAsc(@Param("groupId") UUID groupId,
                                                                                   @Param("from") Instant from, @Param("to") Instant to);

    long countByGroupIdAndScheduledStartAtBetween(UUID groupId, Instant from, Instant to);
    long countByStatus(SessionStatus status);

    List<Session> findByGroupIdInAndScheduledStartAtBetweenOrderByScheduledStartAtAsc(Collection<UUID> groupIds,
                                                                                     Instant from, Instant to);

    @Query("""
      select s from Session s
      where s.verseActivityEnabled = true and s.status <> 'CANCELLED'
        and s.verseActivityDeadline is not null
        and s.verseActivityDeadline >= :from and s.verseActivityDeadline <= :to
      order by s.verseActivityDeadline asc
      """)
    List<Session> findDueVerseDeadlines(@Param("from") Instant from, @Param("to") Instant to);

    @Query("""
      select count(s) > 0 from Session s
      where s.groupId = :groupId and s.scheduledStartAt >= :from and s.status <> 'CANCELLED'
      """)
    boolean hasUpcomingNonCancelled(@Param("groupId") UUID groupId, @Param("from") Instant from);
}
