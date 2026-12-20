package com.example.quranplatform.common.security;

public interface CurrentUserService {
    CurrentUser requireCurrentUser();
    CurrentUser requirePlatformAdmin();
}
