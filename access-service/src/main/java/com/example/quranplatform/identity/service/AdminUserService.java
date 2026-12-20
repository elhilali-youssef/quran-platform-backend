package com.example.quranplatform.identity.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.identity.dto.InviteUserRequest;
import com.example.quranplatform.identity.dto.SetPlatformAdminRequest;
import com.example.quranplatform.identity.dto.UpdateStatusRequest;
import com.example.quranplatform.identity.dto.UserDto;
import com.example.quranplatform.identity.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface AdminUserService {
    Page<UserDto> list(String q, UserStatus status, Pageable pageable);
    UserDto invite(CurrentUser actor, InviteUserRequest req);
    UserDto updateStatus(CurrentUser actor, UUID userId, UpdateStatusRequest req);
    void setPlatformAdmin(CurrentUser actor, UUID userId, SetPlatformAdminRequest req);
}
