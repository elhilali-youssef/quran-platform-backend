package com.example.quranplatform.notification.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.notification.dto.NotificationDto;
import com.example.quranplatform.notification.dto.NotificationInboxResponse;
import com.example.quranplatform.notification.dto.PreferenceDto;
import com.example.quranplatform.notification.dto.PreferencesUpdateRequest;
import com.example.quranplatform.notification.service.NotificationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Notifications & preferences")
public class NotificationController {
    private final NotificationService service;
    private final CurrentUserService currentUserService;

    @GetMapping("/notifications")
    public NotificationInboxResponse list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                    @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        var result = service.list(currentUserService.requireCurrentUser(), unreadOnly, pageable);
        return NotificationInboxResponse.of(result.page(), result.unreadCount());
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Object> unreadCount() {
        return Map.of("unreadCount", service.unreadCount(currentUserService.requireCurrentUser()));
    }

    @PatchMapping("/notifications/{notificationId}/read")
    public NotificationDto markRead(@PathVariable UUID notificationId) {
        return service.markRead(currentUserService.requireCurrentUser(), notificationId);
    }

    @PatchMapping("/notifications/read-all")
    public Map<String, Object> markAllRead() {
        return service.markAllRead(currentUserService.requireCurrentUser());
    }

    @GetMapping("/users/me/notification-preferences")
    public List<PreferenceDto> getPreferences() {
        return service.getPreferences(currentUserService.requireCurrentUser());
    }

    @PutMapping("/users/me/notification-preferences")
    public List<PreferenceDto> putPreferences(@Valid @RequestBody PreferencesUpdateRequest request) {
        return service.putPreferences(currentUserService.requireCurrentUser(), request);
    }
}
