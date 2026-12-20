package com.example.quranplatform.blackboard.service;

import com.example.quranplatform.blackboard.dto.BlackboardPageDto;
import com.example.quranplatform.blackboard.dto.BlackboardVersionDto;
import com.example.quranplatform.blackboard.dto.BoardDetailDto;
import com.example.quranplatform.blackboard.dto.BoardSummaryDto;
import com.example.quranplatform.blackboard.dto.CreateBoardRequest;
import com.example.quranplatform.blackboard.dto.CreatePageRequest;
import com.example.quranplatform.blackboard.dto.ExportResultDto;
import com.example.quranplatform.blackboard.dto.SaveDocumentRequest;
import com.example.quranplatform.common.security.CurrentUser;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface BlackboardService {
    BoardDetailDto createBoard(CurrentUser actor, UUID sessionId, CreateBoardRequest req);
    List<BoardSummaryDto> listForSession(CurrentUser actor, UUID sessionId);
    BoardDetailDto getBoard(CurrentUser actor, UUID boardId);
    BlackboardPageDto addPage(CurrentUser actor, UUID boardId, CreatePageRequest req);
    BlackboardVersionDto saveDocument(CurrentUser actor, UUID pageId, SaveDocumentRequest req);
    List<BlackboardVersionDto> listVersions(CurrentUser actor, UUID pageId);
    BlackboardVersionDto restoreVersion(CurrentUser actor, UUID pageId, UUID versionId);
    ExportResultDto export(CurrentUser actor, UUID pageId, UUID requestedVersionId);
    Map<String, Object> pageWithDocument(CurrentUser actor, UUID pageId);
}
