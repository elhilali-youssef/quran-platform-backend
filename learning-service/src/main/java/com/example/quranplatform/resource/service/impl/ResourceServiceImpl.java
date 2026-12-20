package com.example.quranplatform.resource.service.impl;

import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.common.storage.StoredObjectMetadata;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.resource.dto.CompleteUploadRequest;
import com.example.quranplatform.resource.dto.DownloadDto;
import com.example.quranplatform.resource.dto.ResourceDto;
import com.example.quranplatform.resource.dto.UploadIntentDto;
import com.example.quranplatform.resource.dto.UploadIntentRequest;
import com.example.quranplatform.resource.entity.Resource;
import com.example.quranplatform.resource.entity.ResourcePurpose;
import com.example.quranplatform.resource.entity.ResourceStatus;
import com.example.quranplatform.resource.entity.ScanStatus;
import com.example.quranplatform.resource.repository.ResourceRepository;
import com.example.quranplatform.resource.service.ResourceFileInspector;
import com.example.quranplatform.resource.service.ResourceService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ResourceServiceImpl implements ResourceService {
    private static final Logger log = LoggerFactory.getLogger(ResourceServiceImpl.class);
    private static final int PREFIX_BYTES = 4096;

    private final ResourceRepository repository;
    private final ResourceFileInspector inspector;
    private final ObjectStorage objectStorage;
    private final AccessInternalClient access;
    private final AuditService auditService;
    private final AppProperties properties;

    private ResourceDto toDto(Resource r) {
        return new ResourceDto(r.getId(), r.getOwnerId(), r.getGroupId(), r.getPurpose().name(), r.getTitle(), r.getDescription(),
                r.getOriginalFilename(), r.getContentType(), r.getSizeBytes(), r.getChecksumSha256(), r.getStatus().name(),
                r.getScanStatus().name(), r.getScanDetail(), r.getCreatedBy(), r.getUploadExpiresAt(), r.getUploadedAt(),
                r.getScannedAt(), r.getCreatedAt());
    }

    @Transactional
    public UploadIntentDto createUploadIntent(CurrentUser actor, UploadIntentRequest req) {
        if (req.sizeBytes() <= 0) throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "sizeBytes must be positive.");
        if (req.sizeBytes() > properties.getStorage().getMaxUploadBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, ErrorCodes.VALIDATION_FAILED,
                    "File exceeds the maximum allowed upload size of " + properties.getStorage().getMaxUploadBytes() + " bytes.");
        }
        String contentType = inspector.validateContentType(req.contentType());
        ResourcePurpose purpose = req.purpose() == null ? ResourcePurpose.GENERAL : req.purpose();
        if (purpose == ResourcePurpose.STUDENT_SUBMISSION || purpose == ResourcePurpose.RECITATION_AUDIO) {
            boolean student = access.isActiveStudentInGroup(actor.id(), req.groupId(), java.time.LocalDate.now());
            if (!student && !actor.platformAdmin()) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only an active student of this group may upload a student submission.");
            }
            if (purpose == ResourcePurpose.RECITATION_AUDIO && !properties.getPolicy().isStudentAudioSubmissionsEnabled()) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FEATURE_DISABLED, "Student audio submissions are disabled by policy.");
            }
        } else {
            if (!access.canTeachGroup(actor, req.groupId()) && !actor.platformAdmin()) {
                throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Teacher access to this group is required to upload course materials.");
            }
        }
        UUID id = UUID.randomUUID();
        String safe = ResourceFileInspector.safeFilename(req.filename());
        String objectKey = "groups/" + req.groupId() + "/resources/" + id + "/" + safe;
        long ttl = properties.getSecurity().getUploadTokenTtlSeconds();
        Resource r = new Resource();
        r.setId(id);
        r.setOwnerId(actor.id());
        r.setGroupId(req.groupId());
        r.setPurpose(purpose);
        r.setTitle(req.title().trim());
        r.setDescription(req.description());
        r.setOriginalFilename(safe);
        r.setContentType(contentType);
        r.setSizeBytes(req.sizeBytes());
        r.setChecksumSha256(req.checksumSha256() == null || req.checksumSha256().isBlank() ? null : req.checksumSha256().toLowerCase());
        r.setObjectKey(objectKey);
        r.setStatus(ResourceStatus.AWAITING_UPLOAD);
        r.setScanStatus(ScanStatus.NOT_STARTED);
        r.setCreatedBy(actor.id());
        r.setUploadExpiresAt(Instant.now().plusSeconds(ttl));
        repository.save(r);
        String uploadUrl = objectStorage.createUploadUrl(objectKey, contentType, properties.getStorage().getMaxUploadBytes());
        auditService.record(actor.id(), actor.keycloakSubject(), "RESOURCE_UPLOAD_INTENT_CREATED", "RESOURCE", id.toString(),
                null, Map.of("groupId", req.groupId().toString(), "purpose", purpose.name(), "contentType", contentType, "sizeBytes", req.sizeBytes()), null);
        return new UploadIntentDto(id, objectKey, uploadUrl, "PUT", properties.getStorage().getMaxUploadBytes(), contentType, r.getUploadExpiresAt());
    }

    @Transactional
    public ResourceDto completeUpload(CurrentUser actor, UUID resourceId, CompleteUploadRequest req) {
        Resource r = repository.findById(resourceId).orElseThrow(() -> ApiException.notFound("Resource"));
        if (!r.getOwnerId().equals(actor.id()) && !actor.platformAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN, "Only the uploader can confirm this upload.");
        }
        if (r.getStatus() == ResourceStatus.AVAILABLE) return toDto(r);
        if (r.getStatus() != ResourceStatus.AWAITING_UPLOAD) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This upload cannot be confirmed in its current state (" + r.getStatus() + ").");
        }
        if (r.getUploadExpiresAt() != null && r.getUploadExpiresAt().isBefore(Instant.now())) {
            r.setStatus(ResourceStatus.EXPIRED);
            repository.save(r);
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The upload intent has expired. Request a new upload intent.");
        }
        StoredObjectMetadata meta = objectStorage.head(r.getObjectKey());
        if (meta == null) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "No uploaded object was found for this upload intent.");
        }
        if (meta.sizeBytes() != r.getSizeBytes()) {
            r.setStatus(ResourceStatus.REJECTED);
            r.setScanStatus(ScanStatus.REJECTED);
            r.setScanDetail("Uploaded size " + meta.sizeBytes() + " does not match declared size " + r.getSizeBytes() + ".");
            repository.save(r);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCodes.VALIDATION_FAILED, r.getScanDetail());
        }
        String expectedChecksum = r.getChecksumSha256();
        if (req != null && req.checksumSha256() != null && !req.checksumSha256().isBlank()) {
            String supplied = req.checksumSha256().trim().toLowerCase();
            if (expectedChecksum != null && !expectedChecksum.equals(supplied)) {
                throw ApiException.badRequest(ErrorCodes.VALIDATION_FAILED, "Confirmation checksum does not match the upload intent checksum.");
            }
            expectedChecksum = supplied;
        }
        if (expectedChecksum != null && meta.checksumSha256() != null && !expectedChecksum.equalsIgnoreCase(meta.checksumSha256())) {
            r.setStatus(ResourceStatus.REJECTED);
            r.setScanStatus(ScanStatus.REJECTED);
            r.setScanDetail("Uploaded content checksum does not match the declared checksum.");
            repository.save(r);
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCodes.VALIDATION_FAILED, r.getScanDetail());
        }
        r.setChecksumSha256(meta.checksumSha256());
        r.setUploadedAt(Instant.now());
        r.setUploadConfirmedAt(Instant.now());
        r.setStatus(ResourceStatus.SCANNING);
        r.setScanStatus(ScanStatus.PENDING);
        r.setScanStartedAt(Instant.now());
        repository.save(r);
        return scan(r);
    }

    /** Runs the synchronous inspection boundary. Replace/extend with an asynchronous antivirus scanner in production. */
    @Transactional
    private ResourceDto scan(Resource r) {
        try (InputStream in = objectStorage.get(r.getObjectKey())) {
            byte[] prefix = in.readNBytes(PREFIX_BYTES);
            ResourceFileInspector.Inspection result = inspector.inspect(r.getContentType(), prefix);
            r.setScannedAt(Instant.now());
            if (result.accepted()) {
                r.setStatus(ResourceStatus.AVAILABLE);
                r.setScanStatus(ScanStatus.CLEAN);
                r.setScanDetail(result.detail());
            } else {
                r.setStatus(ResourceStatus.REJECTED);
                r.setScanStatus(ScanStatus.REJECTED);
                r.setScanDetail(result.detail());
                objectStorage.delete(r.getObjectKey());
            }
        } catch (Exception e) {
            log.warn("Scan failed for resource {}: {}", r.getId(), e.getMessage());
            r.setStatus(ResourceStatus.REJECTED);
            r.setScanStatus(ScanStatus.REJECTED);
            r.setScanDetail("File could not be read during scanning.");
            r.setScannedAt(Instant.now());
        }
        Resource saved = repository.save(r);
        auditService.record(null, "system", saved.getStatus() == ResourceStatus.AVAILABLE ? "RESOURCE_SCAN_PASSED" : "RESOURCE_SCAN_FAILED",
                "RESOURCE", saved.getId().toString(), null, Map.of("status", saved.getStatus().name(), "detail", saved.getScanDetail() == null ? "" : saved.getScanDetail()), null);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public ResourceDto get(CurrentUser actor, UUID resourceId) {
        Resource r = requireReadable(actor, resourceId);
        return toDto(r);
    }

    @Transactional(readOnly = true)
    public Resource requireReadable(CurrentUser actor, UUID resourceId) {
        Resource r = repository.findById(resourceId).orElseThrow(() -> ApiException.notFound("Resource"));
        if (!canRead(actor, r)) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You do not have access to this resource.");
        return r;
    }

    @Transactional(readOnly = true)
    private boolean canRead(CurrentUser actor, Resource r) {
        if (actor.platformAdmin() || r.getOwnerId().equals(actor.id())) return true;
        UUID groupId = r.getGroupId();
        if (groupId == null) return false;
        if (access.canTeachGroup(actor, groupId) || access.canCoordinateGroup(actor, groupId)) return true;
        if (r.getPurpose() == ResourcePurpose.COURSE_MATERIAL) {
            return access.canViewGroup(actor, groupId);
        }
        return false;
    }

    @Transactional(readOnly = true)
    public DownloadDto download(CurrentUser actor, UUID resourceId) {
        Resource r = requireReadable(actor, resourceId);
        if (r.getStatus() != ResourceStatus.AVAILABLE || r.getScanStatus() != ScanStatus.CLEAN) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This resource is not available for download.");
        }
        long ttl = properties.getSecurity().getDownloadTokenTtlSeconds();
        String url = objectStorage.createDownloadUrl(r.getObjectKey(), r.getOriginalFilename(), ttl);
        auditService.record(actor.id(), actor.keycloakSubject(), "RESOURCE_DOWNLOAD_LINK_ISSUED", "RESOURCE", r.getId().toString(), null,
                Map.of("groupId", r.getGroupId() == null ? "" : r.getGroupId().toString()), null);
        return new DownloadDto(r.getId(), url, r.getOriginalFilename(), ttl);
    }

    @Transactional(readOnly = true)
    public Resource requireAvailableOwned(CurrentUser actor, UUID resourceId) {
        Resource r = repository.findById(resourceId).orElseThrow(() -> ApiException.notFound("Resource"));
        if (!r.getOwnerId().equals(actor.id()) && !actor.platformAdmin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "You can only attach your own uploaded resources.");
        }
        if (r.getStatus() != ResourceStatus.AVAILABLE) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "The attached resource is not available.");
        }
        return r;
    }

    @Transactional(readOnly = true)
    private List<ResourceDto> courseMaterials(UUID groupId) {
        return repository.findByGroupIdAndPurposeAndStatusOrderByCreatedAtDesc(groupId, ResourcePurpose.COURSE_MATERIAL, ResourceStatus.AVAILABLE)
                .stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<ResourceDto> listReadableForGroup(CurrentUser actor, UUID groupId) {
        return repository.findByGroupIdAndStatusOrderByCreatedAtDesc(groupId, ResourceStatus.AVAILABLE).stream()
                .filter(r -> r.getPurpose() == ResourcePurpose.COURSE_MATERIAL || r.getPurpose() == ResourcePurpose.GENERAL)
                .filter(r -> canRead(actor, r))
                .map(this::toDto)
                .toList();
    }

    @Scheduled(fixedDelayString = "${app.jobs.scan-interval-ms:5000}")
    @Transactional
    public void cleanupAndRescan() {
        if (!properties.getJobs().isEnabled()) return;
        Instant now = Instant.now();
        for (Resource expired : repository.findExpired(ResourceStatus.AWAITING_UPLOAD, now)) {
            expired.setStatus(ResourceStatus.EXPIRED);
            expired.setScanDetail("Upload intent expired before completion.");
            repository.save(expired);
        }
        for (Resource stuck : repository.findStuck(ResourceStatus.SCANNING, now.minusSeconds(300))) {
            scan(stuck);
        }
    }
}
