package com.example.quranplatform.notification.client;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import org.springframework.stereotype.Component;

/** HTTP client for notification-service internal APIs. */
@Component
public class NotificationInternalClient {
    private final InternalClient http;
    private final AppProperties properties;

    public NotificationInternalClient(InternalClient http, AppProperties properties) {
        this.http = http;
        this.properties = properties;
    }

    private String base() { return properties.getClients().getNotificationUrl(); }

    public NotificationDtos.NotificationStats stats() {
        return http.get(base(), "/internal/v1/stats/notifications", NotificationDtos.NotificationStats.class);
    }
}
