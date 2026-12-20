package com.example.quranplatform.assignment.repository;

import com.example.quranplatform.assignment.entity.AssignmentSubmissionReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AssignmentSubmissionReviewRepository extends JpaRepository<AssignmentSubmissionReview, UUID> {
    List<AssignmentSubmissionReview> findBySubmissionIdOrderByCreatedAtAsc(UUID submissionId);
}
