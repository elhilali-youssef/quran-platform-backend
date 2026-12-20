package com.example.quranplatform.session.service;

public interface MeetingProvider {
    String providerName();
    String validateAndNormalizeUrl(String url);
    boolean isSupported();
}
