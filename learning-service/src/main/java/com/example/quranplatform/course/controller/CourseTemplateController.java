package com.example.quranplatform.course.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.course.dto.CreateTemplateRequest;
import com.example.quranplatform.course.dto.TemplateDto;
import com.example.quranplatform.course.service.CourseTemplateService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/v1/course-templates")
@RequiredArgsConstructor
@Tag(name = "Course templates")
public class CourseTemplateController {
    private final CourseTemplateService service;
    private final CurrentUserService currentUserService;

    @GetMapping
    public List<TemplateDto> list(@RequestParam(required = false) String category,
                                                        @RequestParam(required = false) String level,
                                                        @RequestParam(required = false) String locale,
                                                        @RequestParam(required = false) String query) {
        return service.list(category, level, locale, query);
    }

    @GetMapping("/{templateId}")
    public TemplateDto get(@PathVariable UUID templateId) {
        return service.get(templateId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TemplateDto create(@Valid @RequestBody CreateTemplateRequest request) {
        return service.createCustom(currentUserService.requireCurrentUser(), request);
    }
}
