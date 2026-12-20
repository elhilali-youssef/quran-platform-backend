package com.example.quranplatform.course.repository;

import com.example.quranplatform.course.entity.CourseTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseTemplateRepository extends JpaRepository<CourseTemplate, UUID> {
    Optional<CourseTemplate> findByTemplateKey(String templateKey);
    boolean existsByTemplateKey(String templateKey);

    @Query("""
      select t from CourseTemplate t
      where t.status = com.example.quranplatform.course.entity.CourseTemplateStatus.ACTIVE
        and (:category is null or t.category = :category)
        and (:level is null or t.level = :level)
        and (:locale is null or t.locale = :locale)
        and (:q is null or lower(t.title) like lower(concat('%', cast(:q as string), '%'))
             or lower(coalesce(t.description, '')) like lower(concat('%', cast(:q as string), '%')))
      order by t.system desc, t.title asc
      """)
    List<CourseTemplate> search(@Param("category") String category, @Param("level") String level,
                                @Param("locale") String locale, @Param("q") String q);
}
