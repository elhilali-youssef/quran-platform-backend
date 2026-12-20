package com.example.quranplatform.group.repository;

import com.example.quranplatform.group.entity.GroupMembership;
import com.example.quranplatform.group.entity.MembershipRole;
import com.example.quranplatform.group.entity.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GroupMembershipRepository extends JpaRepository<GroupMembership, UUID> {
    List<GroupMembership> findByGroupIdOrderByCreatedAtAsc(UUID groupId);
    List<GroupMembership> findByGroupIdAndStatus(UUID groupId, MembershipStatus status);
    List<GroupMembership> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @Query("""
      select m from GroupMembership m
      where m.userId = :userId and m.role = :role and m.status = :status
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    List<GroupMembership> findEffective(@Param("userId") UUID userId, @Param("role") MembershipRole role,
                                        @Param("status") MembershipStatus status, @Param("date") LocalDate date);

    @Query("""
      select m from GroupMembership m
      where m.groupId = :groupId and m.role = :role and m.status = :status
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    List<GroupMembership> findEffectiveInGroup(@Param("groupId") UUID groupId, @Param("role") MembershipRole role,
                                               @Param("status") MembershipStatus status, @Param("date") LocalDate date);

    default List<GroupMembership> findActiveInGroup(UUID groupId, MembershipRole role, LocalDate date) {
        return findEffectiveInGroup(groupId, role, MembershipStatus.ACTIVE, date);
    }

    default List<GroupMembership> findActiveForUser(UUID userId, MembershipRole role, LocalDate date) {
        return findEffective(userId, role, MembershipStatus.ACTIVE, date);
    }

    @Query("""
      select count(m) > 0 from GroupMembership m
      where m.groupId = :groupId and m.userId = :userId and m.role = :role and m.status = 'ACTIVE'
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    boolean existsActive(@Param("groupId") UUID groupId, @Param("userId") UUID userId,
                         @Param("role") MembershipRole role, @Param("date") LocalDate date);

    @Query("""
      select count(m) > 0 from GroupMembership m
      where m.groupId = :groupId and m.userId = :userId and m.role = :role
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    boolean existedAtDate(@Param("groupId") UUID groupId, @Param("userId") UUID userId,
                          @Param("role") MembershipRole role, @Param("date") LocalDate date);

    @Query("""
      select m from GroupMembership m
      where m.groupId = :groupId and m.userId = :userId and m.role = :role
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    List<GroupMembership> findHistoryAtDate(@Param("groupId") UUID groupId, @Param("userId") UUID userId,
                                            @Param("role") MembershipRole role, @Param("date") LocalDate date);

    Optional<GroupMembership> findFirstByGroupIdAndUserIdAndRoleAndStatus(UUID groupId, UUID userId, MembershipRole role, MembershipStatus status);

    @Query("""
      select m from GroupMembership m
      where m.userId = :userId and m.status = 'ACTIVE'
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    List<GroupMembership> findCurrentByUserId(@Param("userId") UUID userId, @Param("date") LocalDate date);

    @Query("""
      select distinct m.groupId from GroupMembership m
      where m.userId = :userId and m.status = 'ACTIVE'
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    List<UUID> findActiveGroupIds(@Param("userId") UUID userId, @Param("date") LocalDate date);

    @Query("""
      select distinct m.groupId from GroupMembership m
      where m.userId = :userId and m.status = 'ACTIVE' and m.role = :role
        and m.validFrom <= :date and (m.validUntil is null or m.validUntil >= :date)
      """)
    List<UUID> findActiveGroupIdsByRole(@Param("userId") UUID userId, @Param("role") MembershipRole role, @Param("date") LocalDate date);

    List<GroupMembership> findByGroupIdInAndStatus(Collection<UUID> groupIds, MembershipStatus status);
}
