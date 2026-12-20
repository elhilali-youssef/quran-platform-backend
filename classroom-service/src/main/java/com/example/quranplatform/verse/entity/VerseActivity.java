package com.example.quranplatform.verse.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "verse_activities", uniqueConstraints = {
        @UniqueConstraint(name = "uq_verse_activity_session_student", columnNames = {"session_id", "student_id"})
}, indexes = {
        @Index(name = "idx_verse_activities_session", columnList = "session_id, created_at"),
        @Index(name = "idx_verse_activities_student", columnList = "student_id")
})
@Getter @Setter @NoArgsConstructor
public class VerseActivity extends BaseEntity {
    @Column(nullable = false)
    private UUID sessionId;
    @Column(nullable = false)
    private UUID groupId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private UUID editionId;
    @Column(nullable = false)
    private UUID ayahId;
    @Column(nullable = false)
    private int surahNumber;
    @Column(nullable = false)
    private int ayahNumber;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private VerseActivityType activityType = VerseActivityType.TADABBUR;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String definitionsJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String sectionsJson;
    @Column(columnDefinition = "text")
    private String speechText;
    @Column(columnDefinition = "text")
    private String reflectionText;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VerseActivityStatus status = VerseActivityStatus.SUBMITTED;
    private Instant submittedAt = Instant.now();
    @Column(columnDefinition = "text")
    private String teacherFeedback;
    private UUID reviewedBy;
    private Instant reviewedAt;
    private Integer presentedOrder;
    private Instant presentedAt;
    private UUID presentedBy;
    @Column(nullable = false)
    private int statusVersion = 0;
}
