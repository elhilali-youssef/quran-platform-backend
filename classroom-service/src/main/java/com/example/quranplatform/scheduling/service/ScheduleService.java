package com.example.quranplatform.scheduling.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.scheduling.dto.CreateScheduleRequest;
import com.example.quranplatform.scheduling.dto.PatchScheduleRequest;
import com.example.quranplatform.scheduling.dto.ScheduleDto;

import java.util.List;
import java.util.UUID;

public interface ScheduleService {
    List<ScheduleDto> list(CurrentUser actor, UUID groupId);
    ScheduleDto create(CurrentUser actor, UUID groupId, CreateScheduleRequest req);
    ScheduleDto patch(CurrentUser actor, UUID scheduleId, PatchScheduleRequest req);
    int generateFutureSessions();
}
