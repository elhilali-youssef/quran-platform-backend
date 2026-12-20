package com.example.quranplatform.identity.controller;

import com.example.quranplatform.common.api.PageResponse;
import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.identity.dto.InviteUserRequest;
import com.example.quranplatform.identity.dto.SetPlatformAdminRequest;
import com.example.quranplatform.identity.dto.UpdateStatusRequest;
import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.entity.UserStatus;
import com.example.quranplatform.identity.service.AdminUserService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@Tag(name = "Admin - Users")
public class AdminUserController {
    private final AdminUserService service;
    private final CurrentUserService currentUserService;

    @GetMapping
    public PageResponse<UserDto> list(@RequestParam(required = false) String q,
                                                      @RequestParam(required = false) UserStatus status,
                                                      @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        currentUserService.requirePlatformAdmin();
        return PageResponse.of(service.list(q, status, pageable));
    }

    @PostMapping
    public UserDto invite(@Valid @RequestBody InviteUserRequest request) {
        return service.invite(currentUserService.requirePlatformAdmin(), request);
    }

    @PatchMapping("/{userId}/status")
    public UserDto updateStatus(@PathVariable UUID userId, @Valid @RequestBody UpdateStatusRequest request) {
        return service.updateStatus(currentUserService.requirePlatformAdmin(), userId, request);
    }

    @PatchMapping("/{userId}/platform-admin")
    public void setPlatformAdmin(@PathVariable UUID userId, @Valid @RequestBody SetPlatformAdminRequest request) {
        service.setPlatformAdmin(currentUserService.requirePlatformAdmin(), userId, request);
    }
}
