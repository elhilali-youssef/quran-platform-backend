package com.example.quranplatform.session.service;

import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * MVP meeting provider boundary: stores and validates a Google Meet URL.
 * It intentionally does not call Google Calendar/Meet APIs or embed the Meet UI.
 */
@Component
public class UrlMeetingProvider implements MeetingProvider {
    private static final Pattern MEET_CODE = Pattern.compile("^/([a-z]{3}-[a-z]{4}-[a-z]{3})/?$");

    @Override public String providerName() { return "google-meet-url"; }
    @Override public boolean isSupported() { return true; }

    @Override
    public String validateAndNormalizeUrl(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            URI uri = URI.create(url.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("scheme");
            if (uri.getHost() == null || !uri.getHost().toLowerCase(Locale.ROOT).equals("meet.google.com")) throw new IllegalArgumentException("host");
            if (uri.getPath() == null || !MEET_CODE.matcher(uri.getPath().toLowerCase(Locale.ROOT)).matches()) throw new IllegalArgumentException("code");
            return "https://meet.google.com" + uri.getPath().toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED,
                    "meetUrl must be a valid Google Meet link such as https://meet.google.com/abc-defg-hij.");
        }
    }
}
