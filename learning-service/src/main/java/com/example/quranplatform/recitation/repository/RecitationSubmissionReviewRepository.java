package com.example.quranplatform.recitation.repository;

import com.example.quranplatform.recitation.entity.RecitationSubmissionReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RecitationSubmissionReviewRepository extends JpaRepository<RecitationSubmissionReview, UUID> {
    List<RecitationSubmissionReview> findByRecitationSubmissionIdOrderByCreatedAtAsc(UUID recitationSubmissionId);
}
