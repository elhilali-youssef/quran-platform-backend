package com.example.quranplatform.recitation.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.recitation.dto.TajweedRuleDto;
import com.example.quranplatform.recitation.dto.TajweedRuleRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/tajweed-rules")
@RequiredArgsConstructor
@Tag(name = "Admin - Tajweed taxonomy")
public class AdminRecitationController {
    private final RecitationService service;
    private final CurrentUserService currentUserService;

    @GetMapping
    public List<TajweedRuleDto> list() {
        return service.listAllRules(currentUserService.requireCurrentUser());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TajweedRuleDto create(@Valid @RequestBody TajweedRuleRequest request) {
        return service.createRule(currentUserService.requireCurrentUser(), request);
    }

    @PatchMapping("/{ruleId}")
    public TajweedRuleDto update(@PathVariable UUID ruleId,
                                                   @Valid @RequestBody TajweedRuleRequest request) {
        return service.updateRule(currentUserService.requireCurrentUser(), ruleId, request);
    }
}
