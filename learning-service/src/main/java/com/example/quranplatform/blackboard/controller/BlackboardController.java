package com.example.quranplatform.blackboard.controller;

import com.example.quranplatform.blackboard.dto.BlackboardPageDto;
import com.example.quranplatform.blackboard.dto.BlackboardVersionDto;
import com.example.quranplatform.blackboard.dto.BoardDetailDto;
import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.blackboard.dto.CreateBoardRequest;
import com.example.quranplatform.blackboard.dto.CreatePageRequest;
import com.example.quranplatform.blackboard.dto.ExportResultDto;
import com.example.quranplatform.blackboard.dto.SaveDocumentRequest;
import com.example.quranplatform.blackboard.service.BlackboardService;
import com.example.quranplatform.common.security.CurrentUserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Blackboards")
public class BlackboardController {
    private final BlackboardService service;
    private final CurrentUserService currentUserService;

    @PostMapping("/sessions/{sessionId}/blackboards")
    @ResponseStatus(HttpStatus.CREATED)
    public BoardDetailDto create(@PathVariable UUID sessionId,
                                                   @Valid @RequestBody CreateBoardRequest request) {
        return service.createBoard(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @GetMapping("/sessions/{sessionId}/blackboards")
    public List<BoardSummaryDto> list(@PathVariable UUID sessionId) {
        return service.listForSession(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/blackboards/{boardId}")
    public BoardDetailDto get(@PathVariable UUID boardId) {
        return service.getBoard(currentUserService.requireCurrentUser(), boardId);
    }

    @PostMapping("/blackboards/{boardId}/pages")
    @ResponseStatus(HttpStatus.CREATED)
    public BlackboardPageDto addPage(@PathVariable UUID boardId,
                                             @Valid @RequestBody(required = false) CreatePageRequest request) {
        return service.addPage(currentUserService.requireCurrentUser(), boardId,
                request == null ? new CreatePageRequest(null) : request);
    }

    @PutMapping("/blackboard-pages/{pageId}/document")
    public BlackboardVersionDto saveDocument(@PathVariable UUID pageId,
                                                     @Valid @RequestBody SaveDocumentRequest request) {
        return service.saveDocument(currentUserService.requireCurrentUser(), pageId, request);
    }

    @GetMapping("/blackboard-pages/{pageId}")
    public Map<String, Object> getPage(@PathVariable UUID pageId) {
        return service.pageWithDocument(currentUserService.requireCurrentUser(), pageId);
    }

    @GetMapping("/blackboard-pages/{pageId}/versions")
    public List<BlackboardVersionDto> versions(@PathVariable UUID pageId) {
        return service.listVersions(currentUserService.requireCurrentUser(), pageId);
    }

    @PostMapping("/blackboard-pages/{pageId}/restore/{versionId}")
    public BlackboardVersionDto restore(@PathVariable UUID pageId, @PathVariable UUID versionId) {
        return service.restoreVersion(currentUserService.requireCurrentUser(), pageId, versionId);
    }

    @PostMapping("/blackboard-pages/{pageId}/export")
    public ExportResultDto export(@PathVariable UUID pageId,
                                                    @RequestParam(required = false) UUID versionId) {
        return service.export(currentUserService.requireCurrentUser(), pageId, versionId);
    }
}
