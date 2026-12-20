package com.example.quranplatform.course.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "student_lesson_notes", indexes = {
        @Index(name = "idx_lesson_notes_user_lesson", columnList = "user_id, lesson_id")
})
@Getter @Setter @NoArgsConstructor
public class StudentLessonNote extends BaseEntity {
    @Column(nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private UUID lessonId;
    @Column(nullable = false, columnDefinition = "text")
    private String noteText;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NoteVisibility visibility = NoteVisibility.PRIVATE;
}
