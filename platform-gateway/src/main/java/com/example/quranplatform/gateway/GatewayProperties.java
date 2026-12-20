package com.example.quranplatform.gateway;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "gateway")
public class GatewayProperties {
    private Clients clients = new Clients();
    private List<String> corsAllowedOrigins = new ArrayList<>(List.of("http://localhost:4200"));
    private int connectTimeoutMs = 2000;
    private int requestTimeoutSeconds = 60;

    @Getter
    @Setter
    public static class Clients {
        private String accessUrl = "http://localhost:8101";
        private String quranUrl = "http://localhost:8102";
        private String classroomUrl = "http://localhost:8103";
        private String learningUrl = "http://localhost:8104";
        private String notificationUrl = "http://localhost:8105";
        private String reportingUrl = "http://localhost:8106";
        private String adminUrl = "http://localhost:8107";
    }
}
