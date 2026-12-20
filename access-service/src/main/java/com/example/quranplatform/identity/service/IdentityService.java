package com.example.quranplatform.identity.service;

import com.example.quranplatform.common.security.CurrentUser;
import com.example.quranplatform.identity.dto.UpdateMeRequest;
import com.example.quranplatform.identity.dto.UserDto;

public interface IdentityService {

    UserDto updateMe(CurrentUser actor, UpdateMeRequest req);
    UserDto getMe(CurrentUser actor);
}
