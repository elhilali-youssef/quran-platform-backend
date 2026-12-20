package com.example.quranplatform.session.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.session.dto.CancelRequest;
import com.example.quranplatform.session.dto.CreateSessionRequest;
import com.example.quranplatform.session.dto.PatchSessionRequest;
import com.example.quranplatform.session.dto.QuranRefDto;
import com.example.quranplatform.session.dto.SessionDto;
import com.example.quranplatform.session.dto.SessionHistoryDto;
import com.example.quranplatform.session.dto.SummaryDto;
import com.example.quranplatform.session.dto.SummaryRequest;
import com.example.quranplatform.session.entity.Session;
import com.example.quranplatform.session.entity.SessionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SessionService {
    SessionDto toDto(Session s);
    SessionDto createOneOff(CurrentUser actor, UUID groupId, CreateSessionRequest req);
    Session createGeneratedOccurrence(UUID groupId, UUID scheduleId, Instant startAt, Instant endAt, String timezone, String defaultTopic, String meetUrl, String generationKey, UUID createdBy);
    Session requireSession(UUID sessionId);
    Session requireVisibleSession(CurrentUser actor, UUID sessionId);
    boolean canViewSession(CurrentUser actor, Session s);
    SessionDto get(CurrentUser actor, UUID sessionId);
    Page<SessionDto> listForGroup(CurrentUser actor, UUID groupId, Instant from, Instant to, SessionStatus status, Pageable pageable);
    List<SessionDto> upcomingFor(CurrentUser actor, int limit);
    SessionDto publish(CurrentUser actor, UUID sessionId);
    SessionDto startLive(CurrentUser actor, UUID sessionId);
    SessionDto complete(CurrentUser actor, UUID sessionId, String reason);
    SessionDto cancel(CurrentUser actor, UUID sessionId, CancelRequest req);
    SessionDto patch(CurrentUser actor, UUID sessionId, PatchSessionRequest req);
    List<SessionHistoryDto> history(CurrentUser actor, UUID sessionId);
    List<QuranRefDto> quranReferences(CurrentUser actor, UUID sessionId);
    SummaryDto summary(CurrentUser actor, UUID sessionId);
    SummaryDto upsertSummary(CurrentUser actor, UUID sessionId, SummaryRequest req);
    SummaryDto publishSummary(CurrentUser actor, UUID sessionId);
    void markAttendanceFinalized(UUID sessionId, UUID actorId);
}
