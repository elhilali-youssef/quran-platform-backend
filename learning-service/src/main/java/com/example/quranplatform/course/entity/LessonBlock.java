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
@Table(name = "lesson_blocks", indexes = {
        @Index(name = "idx_lesson_blocks_lesson", columnList = "lesson_id, order_index")
})
@Getter @Setter @NoArgsConstructor
public class LessonBlock extends BaseEntity {
    @Column(nullable = false)
    private UUID lessonId;
    @Column(nullable = false, length = 40)
    private String type;
    @Column(nullable = false)
    private int schemaVersion = 1;
    @Column(nullable = false)
    private int orderIndex;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String contentJson = "{}";
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String settingsJson;
}
