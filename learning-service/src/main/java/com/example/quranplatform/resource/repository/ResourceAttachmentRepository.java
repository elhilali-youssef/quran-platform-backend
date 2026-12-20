package com.example.quranplatform.resource.repository;

import com.example.quranplatform.resource.entity.ResourceAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ResourceAttachmentRepository extends JpaRepository<ResourceAttachment, UUID> {
    List<ResourceAttachment> findByTargetTypeAndTargetId(String targetType, UUID targetId);
}
