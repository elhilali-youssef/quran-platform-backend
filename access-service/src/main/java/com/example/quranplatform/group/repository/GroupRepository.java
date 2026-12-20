package com.example.quranplatform.group.repository;

import com.example.quranplatform.group.entity.Group;
import com.example.quranplatform.group.entity.GroupStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface GroupRepository extends JpaRepository<Group, UUID> {
    boolean existsByCodeIgnoreCase(String code);
    Page<Group> findByIdIn(Collection<UUID> ids, Pageable pageable);
    Page<Group> findByStatus(GroupStatus status, Pageable pageable);
    List<Group> findByStatus(GroupStatus status);
    long countByStatus(GroupStatus status);
}
