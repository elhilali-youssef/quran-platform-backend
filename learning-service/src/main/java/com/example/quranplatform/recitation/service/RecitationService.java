package com.example.quranplatform.recitation.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.recitation.dto.CorrectionDto;
import com.example.quranplatform.recitation.dto.CreateCorrectionRequest;
import com.example.quranplatform.recitation.dto.PatchCorrectionRequest;
import com.example.quranplatform.recitation.dto.StatusChangeRequest;
import com.example.quranplatform.recitation.dto.TajweedRuleDto;
import com.example.quranplatform.recitation.dto.TajweedRuleRequest;

import java.util.List;
import java.util.UUID;

public interface RecitationService {
    List<TajweedRuleDto> listActiveRules();
    List<TajweedRuleDto> listAllRules(CurrentUser actor);
    TajweedRuleDto createRule(CurrentUser actor, TajweedRuleRequest req);
    TajweedRuleDto updateRule(CurrentUser actor, UUID ruleId, TajweedRuleRequest req);
    CorrectionDto create(CurrentUser actor, UUID sessionId, CreateCorrectionRequest req);
    List<CorrectionDto> listMine(CurrentUser actor, String status);
    List<CorrectionDto> listForStudent(CurrentUser actor, UUID studentId, String status);
    List<CorrectionDto> listForSession(CurrentUser actor, UUID sessionId);
    CorrectionDto get(CurrentUser actor, UUID correctionId);
    CorrectionDto patch(CurrentUser actor, UUID correctionId, PatchCorrectionRequest req);
    CorrectionDto publish(CurrentUser actor, UUID correctionId);
    CorrectionDto recordPractice(CurrentUser actor, UUID correctionId, StatusChangeRequest req);
    CorrectionDto resolve(CurrentUser actor, UUID correctionId, StatusChangeRequest req);
    CorrectionDto reopen(CurrentUser actor, UUID correctionId, StatusChangeRequest req);
}
