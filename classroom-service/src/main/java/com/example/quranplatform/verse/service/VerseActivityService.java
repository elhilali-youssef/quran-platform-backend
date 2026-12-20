package com.example.quranplatform.verse.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.verse.dto.CreateVerseActivityRequest;
import com.example.quranplatform.verse.dto.PresentVerseActivityRequest;
import com.example.quranplatform.verse.dto.ReviewVerseActivityRequest;
import com.example.quranplatform.verse.dto.UpdateVerseActivityRequest;
import com.example.quranplatform.verse.dto.VerseActivityDto;

import java.util.List;
import java.util.UUID;

public interface VerseActivityService {
    VerseActivityDto create(CurrentUser actor, UUID sessionId, CreateVerseActivityRequest req);
    VerseActivityDto update(CurrentUser actor, UUID activityId, UpdateVerseActivityRequest req);
    List<VerseActivityDto> listForSession(CurrentUser actor, UUID sessionId);
    List<VerseActivityDto> listMine(CurrentUser actor);
    VerseActivityDto get(CurrentUser actor, UUID activityId);
    VerseActivityDto review(CurrentUser actor, UUID activityId, ReviewVerseActivityRequest req);
    VerseActivityDto markPresented(CurrentUser actor, UUID activityId, PresentVerseActivityRequest req);
}
