package com.example.quranplatform.session.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.session.dto.WorkspaceDto;

import java.util.UUID;

public interface SessionWorkspaceService {
    WorkspaceDto get(CurrentUser actor, UUID sessionId);
}
