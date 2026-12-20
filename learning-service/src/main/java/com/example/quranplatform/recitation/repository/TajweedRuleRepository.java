package com.example.quranplatform.recitation.repository;

import com.example.quranplatform.recitation.entity.TajweedRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TajweedRuleRepository extends JpaRepository<TajweedRule, UUID> {
    Optional<TajweedRule> findByCodeIgnoreCase(String code);
    List<TajweedRule> findByActiveTrueOrderBySortOrderAscNameArAsc();
    List<TajweedRule> findAllByOrderBySortOrderAscNameArAsc();
}
