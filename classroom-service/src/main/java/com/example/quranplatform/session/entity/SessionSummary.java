package com.example.quranplatform.session.entity;

import com.example.quranplatform.common.api.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "session_summaries")
@Getter @Setter @NoArgsConstructor
public class SessionSummary extends BaseEntity {
    @Column(nullable = false, unique = true)
    private UUID sessionId;
    @Column(nullable = false, columnDefinition = "text")
    private String summaryText;
    @Column(columnDefinition = "text")
    private String lessonNotes;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SummaryStatus status = SummaryStatus.DRAFT;
    private Instant publishedAt;
    private UUID publishedBy;
    @Column(nullable = false)
    private UUID createdBy;

    public enum SummaryStatus { DRAFT, PUBLISHED }
}
