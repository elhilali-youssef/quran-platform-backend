package com.example.quranplatform.blackboard.service.impl;

import com.example.quranplatform.blackboard.dto.BlackboardPageDto;
import com.example.quranplatform.blackboard.dto.BlackboardVersionDto;
import com.example.quranplatform.blackboard.dto.BoardDetailDto;
import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.blackboard.dto.CreateBoardRequest;
import com.example.quranplatform.blackboard.dto.CreatePageRequest;
import com.example.quranplatform.blackboard.dto.ExportResultDto;
import com.example.quranplatform.blackboard.dto.SaveDocumentRequest;
import com.example.quranplatform.blackboard.entity.Blackboard;
import com.example.quranplatform.blackboard.entity.BlackboardPage;
import com.example.quranplatform.blackboard.entity.BlackboardStatus;
import com.example.quranplatform.blackboard.entity.BlackboardVersion;
import com.example.quranplatform.blackboard.entity.BlackboardVisibility;
import com.example.quranplatform.blackboard.repository.BlackboardPageRepository;
import com.example.quranplatform.blackboard.repository.BlackboardRepository;
import com.example.quranplatform.blackboard.repository.BlackboardVersionRepository;
import com.example.quranplatform.blackboard.service.BlackboardDocumentValidator;
import com.example.quranplatform.blackboard.service.BlackboardPngRenderer;
import com.example.quranplatform.blackboard.service.BlackboardService;
import com.example.quranplatform.common.audit.AuditService;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.common.storage.ObjectStorage;
import com.example.quranplatform.access.client.AccessInternalClient;
import com.example.quranplatform.classroom.client.ClassroomInternalClient;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BlackboardServiceImpl implements BlackboardService {
    private final BlackboardRepository boardRepository;
    private final BlackboardPageRepository pageRepository;
    private final BlackboardVersionRepository versionRepository;
    private final BlackboardDocumentValidator validator;
    private final BlackboardPngRenderer pngRenderer;
    private final ClassroomInternalClient sessionService;
    private final AccessInternalClient groupAccess;
    private final ObjectStorage objectStorage;
    private final AuditService auditService;
    private final AppProperties properties;
    private final ObjectMapper objectMapper;

    private boolean canEdit(CurrentUser actor, Blackboard b) {
        if (actor.platformAdmin()) return true;
        if (b.getOwnerId().equals(actor.id())) return true;
        return groupAccess.canTeachGroup(actor, b.getGroupId());
    }

    private void requireCanEdit(CurrentUser actor, Blackboard b) {
        if (!canEdit(actor, b)) {
            throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "Only the board owner or a teacher of this group can modify this blackboard.");
        }
        if (b.getStatus() != BlackboardStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "Archived blackboards cannot be modified.");
        }
    }

    private void requireCanView(CurrentUser actor, Blackboard b) {
        var session = sessionService.requireSession(b.getSessionId());
        sessionService.requireVisibleSession(actor, b.getSessionId());
        if (b.getVisibility() == BlackboardVisibility.PRIVATE) {
            boolean allowed = actor.platformAdmin() || b.getOwnerId().equals(actor.id()) || groupAccess.canTeachGroup(actor, b.getGroupId());
            if (!allowed) throw new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.GROUP_ACCESS_DENIED, "This blackboard is private.");
        }
    }

    @Transactional
    public BoardDetailDto createBoard(CurrentUser actor, UUID sessionId, CreateBoardRequest req) {
        var session = sessionService.requireSession(sessionId);
        groupAccess.requireCanTeachGroup(actor, session.groupId());
        Blackboard b = new Blackboard();
        b.setSessionId(sessionId);
        b.setGroupId(session.groupId());
        b.setTitle(req.title().trim());
        b.setOwnerId(actor.id());
        b.setVisibility(req.visibility() == null ? BlackboardVisibility.CLASS : req.visibility());
        b.setStatus(BlackboardStatus.ACTIVE);
        b.setCreatedBy(actor.id());
        b = boardRepository.save(b);
        BlackboardPage page = new BlackboardPage();
        page.setBoardId(b.getId());
        page.setOrderIndex(0);
        page.setTitle("Page 1");
        page.setCurrentVersionNumber(0);
        page = pageRepository.save(page);
        auditService.record(actor.id(), actor.keycloakSubject(), "BLACKBOARD_CREATED", "BLACKBOARD", b.getId().toString(), null,
                Map.of("sessionId", sessionId.toString(), "visibility", b.getVisibility().name()), null);
        return toDetail(actor, b);
    }

    @Transactional(readOnly = true)
    public List<BoardSummaryDto> listForSession(CurrentUser actor, UUID sessionId) {
        sessionService.requireVisibleSession(actor, sessionId);
        return boardRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .filter(b -> canSeeInList(actor, b))
                .map(this::toSummary).toList();
    }

    private boolean canSeeInList(CurrentUser actor, Blackboard b) {
        if (b.getVisibility() == BlackboardVisibility.CLASS) return true;
        return actor.platformAdmin() || b.getOwnerId().equals(actor.id()) || groupAccess.canTeachGroup(actor, b.getGroupId());
    }

    @Transactional(readOnly = true)
    public BoardDetailDto getBoard(CurrentUser actor, UUID boardId) {
        Blackboard b = requireBoard(boardId);
        requireCanView(actor, b);
        return toDetail(actor, b);
    }

    @Transactional
    public BlackboardPageDto addPage(CurrentUser actor, UUID boardId, CreatePageRequest req) {
        Blackboard b = requireBoard(boardId);
        requireCanEdit(actor, b);
        List<BlackboardPage> existing = pageRepository.findByBoardIdOrderByOrderIndexAsc(boardId);
        BlackboardPage page = new BlackboardPage();
        page.setBoardId(boardId);
        page.setOrderIndex(existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getOrderIndex() + 1);
        page.setTitle(req.title() == null || req.title().isBlank() ? "Page " + (existing.size() + 1) : req.title().trim());
        page.setCurrentVersionNumber(0);
        page = pageRepository.save(page);
        auditService.record(actor.id(), actor.keycloakSubject(), "BLACKBOARD_PAGE_CREATED", "BLACKBOARD_PAGE", page.getId().toString(), null,
                Map.of("boardId", boardId.toString(), "title", page.getTitle()), null);
        return toPageDto(page);
    }

    @Transactional
    public BlackboardVersionDto saveDocument(CurrentUser actor, UUID pageId, SaveDocumentRequest req) {
        BlackboardPage page = requirePage(pageId);
        Blackboard b = requireBoard(page.getBoardId());
        requireCanEdit(actor, b);
        if (req.expectedVersion() != page.getCurrentVersionNumber()) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.STALE_VERSION,
                    "The blackboard page has changed. Current version is " + page.getCurrentVersionNumber() + "; reload before saving.");
        }
        String normalized = validator.validateAndNormalize(req.document());
        BlackboardVersion version = new BlackboardVersion();
        version.setPageId(pageId);
        version.setVersionNumber(page.getCurrentVersionNumber() + 1);
        version.setDocumentJson(normalized);
        version.setCreatedBy(actor.id());
        version = versionRepository.save(version);
        page.setCurrentVersionNumber(version.getVersionNumber());
        page.setCurrentVersionId(version.getId());
        page.setCurrentVersionCreatedBy(actor.id());
        page.setCurrentVersionCreatedAt(version.getCreatedAt() == null ? Instant.now() : version.getCreatedAt());
        pageRepository.save(page);
        auditService.record(actor.id(), actor.keycloakSubject(), "BLACKBOARD_DOCUMENT_SAVED", "BLACKBOARD_PAGE", pageId.toString(),
                Map.of("version", version.getVersionNumber() - 1), Map.of("version", version.getVersionNumber()), null);
        return toVersionDto(version);
    }

    @Transactional(readOnly = true)
    public List<BlackboardVersionDto> listVersions(CurrentUser actor, UUID pageId) {
        BlackboardPage page = requirePage(pageId);
        Blackboard b = requireBoard(page.getBoardId());
        requireCanView(actor, b);
        return versionRepository.findByPageIdOrderByVersionNumberDesc(pageId).stream().map(this::toVersionDto).toList();
    }

    @Transactional
    public BlackboardVersionDto restoreVersion(CurrentUser actor, UUID pageId, UUID versionId) {
        BlackboardPage page = requirePage(pageId);
        Blackboard b = requireBoard(page.getBoardId());
        requireCanEdit(actor, b);
        BlackboardVersion source = versionRepository.findById(versionId).orElseThrow(() -> ApiException.notFound("Blackboard version"));
        if (!source.getPageId().equals(pageId)) throw ApiException.notFound("Blackboard version");
        BlackboardVersion version = new BlackboardVersion();
        version.setPageId(pageId);
        version.setVersionNumber(page.getCurrentVersionNumber() + 1);
        version.setDocumentJson(source.getDocumentJson());
        version.setCreatedBy(actor.id());
        version = versionRepository.save(version);
        page.setCurrentVersionNumber(version.getVersionNumber());
        page.setCurrentVersionId(version.getId());
        page.setCurrentVersionCreatedBy(actor.id());
        page.setCurrentVersionCreatedAt(Instant.now());
        pageRepository.save(page);
        auditService.record(actor.id(), actor.keycloakSubject(), "BLACKBOARD_VERSION_RESTORED", "BLACKBOARD_PAGE", pageId.toString(),
                Map.of("restoredFromVersionNumber", source.getVersionNumber()), Map.of("versionNumber", version.getVersionNumber()), null);
        return toVersionDto(version);
    }

    @Transactional
    public ExportResultDto export(CurrentUser actor, UUID pageId, UUID requestedVersionId) {
        BlackboardPage page = requirePage(pageId);
        Blackboard b = requireBoard(page.getBoardId());
        requireCanEdit(actor, b);
        BlackboardVersion version;
        if (requestedVersionId != null) {
            version = versionRepository.findById(requestedVersionId).orElseThrow(() -> ApiException.notFound("Blackboard version"));
            if (!version.getPageId().equals(pageId)) throw ApiException.notFound("Blackboard version");
        } else {
            version = versionRepository.findById(page.getCurrentVersionId()).orElseThrow(() ->
                    new ApiException(HttpStatus.CONFLICT, ErrorCodes.INVALID_STATE, "This page has no saved drawing to export."));
        }
        byte[] png = pngRenderer.render(version.getDocumentJson());
        String key = "blackboards/" + b.getId() + "/" + page.getId() + "/v" + version.getVersionNumber() + ".png";
        objectStorage.put(key, png, "image/png");
        version.setPreviewObjectKey(key);
        versionRepository.save(version);
        long ttl = properties.getSecurity().getDownloadTokenTtlSeconds();
        String url = objectStorage.createDownloadUrl(key, "blackboard-" + page.getId() + "-v" + version.getVersionNumber() + ".png", ttl);
        auditService.record(actor.id(), actor.keycloakSubject(), "BLACKBOARD_EXPORTED", "BLACKBOARD_PAGE", pageId.toString(), null,
                Map.of("versionNumber", version.getVersionNumber(), "bytes", png.length), null);
        return new ExportResultDto(pageId, version.getId(), version.getVersionNumber(), key, "image/png", url, ttl);
    }

    @Transactional(readOnly = true)
    private BoardDetailDto toDetail(CurrentUser actor, Blackboard b) {
        List<BlackboardPageDto> pages = pageRepository.findByBoardIdOrderByOrderIndexAsc(b.getId()).stream().map(this::toPageDto).toList();
        return new BoardDetailDto(b.getId(), b.getSessionId(), b.getGroupId(), b.getTitle(), b.getOwnerId(), b.getVisibility().name(),
                b.getStatus().name(), b.getCreatedBy(), canEdit(actor, b), pages, b.getCreatedAt(), b.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> pageWithDocument(CurrentUser actor, UUID pageId) {
        BlackboardPage page = requirePage(pageId);
        Blackboard b = requireBoard(page.getBoardId());
        requireCanView(actor, b);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("page", toPageDto(page));
        out.put("boardId", b.getId());
        out.put("sessionId", b.getSessionId());
        out.put("canEdit", canEdit(actor, b));
        if (page.getCurrentVersionId() != null) {
            versionRepository.findById(page.getCurrentVersionId()).ifPresent(v -> {
                out.put("version", toVersionDto(v));
            });
        }
        return out;
    }

    private Blackboard requireBoard(UUID boardId) {
        return boardRepository.findById(boardId).orElseThrow(() -> ApiException.notFound("Blackboard"));
    }
    private BlackboardPage requirePage(UUID pageId) {
        return pageRepository.findById(pageId).orElseThrow(() -> ApiException.notFound("Blackboard page"));
    }

    private BoardSummaryDto toSummary(Blackboard b) {
        int pages = pageRepository.findByBoardIdOrderByOrderIndexAsc(b.getId()).size();
        return new BoardSummaryDto(b.getId(), b.getSessionId(), b.getGroupId(), b.getTitle(), b.getOwnerId(), b.getVisibility().name(),
                b.getStatus().name(), b.getCreatedBy(), pages, b.getCreatedAt(), b.getUpdatedAt());
    }
    private BlackboardPageDto toPageDto(BlackboardPage p) {
        return new BlackboardPageDto(p.getId(), p.getOrderIndex(), p.getTitle(), p.getCurrentVersionNumber(), p.getCurrentVersionId(),
                p.getCurrentVersionCreatedBy(), p.getCurrentVersionCreatedAt(), findPreview(p.getCurrentVersionId()));
    }
    private String findPreview(UUID versionId) {
        return versionId == null ? null : versionRepository.findById(versionId).map(BlackboardVersion::getPreviewObjectKey).orElse(null);
    }
    private BlackboardVersionDto toVersionDto(BlackboardVersion v) {
        return new BlackboardVersionDto(v.getId(), v.getPageId(), v.getVersionNumber(), readMap(v.getDocumentJson()), v.getPreviewObjectKey(),
                v.getCreatedBy(), v.getCreatedAt());
    }
    private Map<String, Object> readMap(String json) {
        try { return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {}); }
        catch (Exception e) { throw new IllegalStateException("Stored blackboard document is invalid JSON", e); }
    }
}
