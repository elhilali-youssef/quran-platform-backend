package com.example.quranplatform.identity.controller;

import com.example.quranplatform.common.security.CurrentUserService;
import com.example.quranplatform.identity.dto.UpdateMeRequest;
import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.service.IdentityService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
@Tag(name = "Users")
public class UserController {
    private final IdentityService identityService;
    private final CurrentUserService currentUserService;

    @GetMapping
    public UserDto me() {
        return identityService.getMe(currentUserService.requireCurrentUser());
    }

    @PatchMapping
    public UserDto updateMe(@Valid @RequestBody UpdateMeRequest request) {
        return identityService.updateMe(currentUserService.requireCurrentUser(), request);
    }
}
