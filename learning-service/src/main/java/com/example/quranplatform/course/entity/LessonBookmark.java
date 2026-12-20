package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(name = "lesson_bookmarks", indexes = {
        @Index(name = "idx_lesson_bookmarks_user_lesson", columnList = "user_id, lesson_id")
})
@Getter @Setter @NoArgsConstructor
public class LessonBookmark extends BaseEntity {
    @Column(nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private UUID lessonId;
    private UUID blockId;
    @Column(length = 200)
    private String label;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String lastLocationJson;
}
