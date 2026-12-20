package com.example.quranplatform.course.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.course.dto.CreateTemplateRequest;
import com.example.quranplatform.course.dto.TemplateDto;

import java.util.List;
import java.util.UUID;

public interface CourseTemplateService {
    List<TemplateDto> list(String category, String level, String locale, String query);
    TemplateDto get(UUID templateId);
    TemplateDto createCustom(CurrentUser actor, CreateTemplateRequest req);
    void seedSystemTemplates();
}
