package com.example.quranplatform.scheduling.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.scheduling.dto.CreateScheduleRequest;
import com.example.quranplatform.scheduling.dto.PatchScheduleRequest;
import com.example.quranplatform.scheduling.dto.ScheduleDto;
import com.example.quranplatform.scheduling.service.ScheduleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Schedules")
public class ScheduleController {
    private final ScheduleService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/groups/{groupId}/schedules")
    public List<ScheduleDto> list(@PathVariable UUID groupId) {
        return service.list(currentUserService.requireCurrentUser(), groupId);
    }

    @PostMapping("/groups/{groupId}/schedules")
    public ScheduleDto create(@PathVariable UUID groupId, @Valid @RequestBody CreateScheduleRequest request) {
        return service.create(currentUserService.requireCurrentUser(), groupId, request);
    }

    @PatchMapping("/schedules/{scheduleId}")
    public ScheduleDto patch(@PathVariable UUID scheduleId, @Valid @RequestBody PatchScheduleRequest request) {
        return service.patch(currentUserService.requireCurrentUser(), scheduleId, request);
    }
}
