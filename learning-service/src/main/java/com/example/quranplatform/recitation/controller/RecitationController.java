package com.example.quranplatform.recitation.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.recitation.dto.CorrectionDto;
import com.example.quranplatform.recitation.dto.CreateCorrectionRequest;
import com.example.quranplatform.recitation.dto.PatchCorrectionRequest;
import com.example.quranplatform.recitation.dto.StatusChangeRequest;
import com.example.quranplatform.recitation.dto.TajweedRuleDto;
import com.example.quranplatform.recitation.service.RecitationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Recitation corrections")
public class RecitationController {
    private final RecitationService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/tajweed-rules")
    public List<TajweedRuleDto> rules() {
        return service.listActiveRules();
    }

    @PostMapping("/sessions/{sessionId}/corrections")
    @ResponseStatus(HttpStatus.CREATED)
    public CorrectionDto create(@PathVariable UUID sessionId,
                                                  @Valid @RequestBody CreateCorrectionRequest request) {
        return service.create(currentUserService.requireCurrentUser(), sessionId, request);
    }

    @GetMapping("/sessions/{sessionId}/corrections")
    public List<CorrectionDto> listForSession(@PathVariable UUID sessionId) {
        return service.listForSession(currentUserService.requireCurrentUser(), sessionId);
    }

    @GetMapping("/students/me/corrections")
    public List<CorrectionDto> mine(@RequestParam(required = false) String status) {
        return service.listMine(currentUserService.requireCurrentUser(), status);
    }

    @GetMapping("/students/{studentId}/corrections")
    public List<CorrectionDto> forStudent(@PathVariable UUID studentId,
                                                            @RequestParam(required = false) String status) {
        return service.listForStudent(currentUserService.requireCurrentUser(), studentId, status);
    }

    @GetMapping("/corrections/{correctionId}")
    public CorrectionDto get(@PathVariable UUID correctionId) {
        return service.get(currentUserService.requireCurrentUser(), correctionId);
    }

    @PatchMapping("/corrections/{correctionId}")
    public CorrectionDto patch(@PathVariable UUID correctionId,
                                                 @Valid @RequestBody PatchCorrectionRequest request) {
        return service.patch(currentUserService.requireCurrentUser(), correctionId, request);
    }

    @PostMapping("/corrections/{correctionId}/publish")
    public CorrectionDto publish(@PathVariable UUID correctionId) {
        return service.publish(currentUserService.requireCurrentUser(), correctionId);
    }

    @PostMapping("/corrections/{correctionId}/practice")
    public CorrectionDto practice(@PathVariable UUID correctionId,
                                                    @Valid @RequestBody(required = false) StatusChangeRequest request) {
        return service.recordPractice(currentUserService.requireCurrentUser(), correctionId, request);
    }

    @PostMapping("/corrections/{correctionId}/resolve")
    public CorrectionDto resolve(@PathVariable UUID correctionId,
                                                   @Valid @RequestBody(required = false) StatusChangeRequest request) {
        return service.resolve(currentUserService.requireCurrentUser(), correctionId, request);
    }

    @PostMapping("/corrections/{correctionId}/reopen")
    public CorrectionDto reopen(@PathVariable UUID correctionId,
                                                  @Valid @RequestBody(required = false) StatusChangeRequest request) {
        return service.reopen(currentUserService.requireCurrentUser(), correctionId, request);
    }
}
