package com.example.quranplatform.common.security.keycloak;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

@Configuration
public class KeycloakConfig {
    @Bean
    public KeycloakAuthClient keycloakAuthClient(AppProperties properties, ObjectMapper objectMapper) {
        return new HttpKeycloakAuthClient(properties, objectMapper);
    }

    @Bean
    public KeycloakAdminClient keycloakAdminClient(AppProperties properties, ObjectMapper objectMapper) {
        if (properties.getKeycloak().isAdminEnabled()) {
            return new HttpKeycloakAdminClient(properties, objectMapper);
        }
        return new KeycloakAdminClient() {
            @Override public String createUser(String email, String fullName, boolean platformAdmin) { throw disabled(); }
            @Override public String createSelfRegisteredUser(String email, String fullName, String password) { throw disabled(); }
            @Override public void setEnabled(String keycloakSubject, boolean enabled) { throw disabled(); }
            @Override public void setPlatformAdmin(String keycloakSubject, boolean platformAdmin) { throw disabled(); }
            @Override public void sendInvitationActionsEmail(String keycloakSubject) { throw disabled(); }
            private ApiException disabled() {
                return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.FEATURE_DISABLED,
                        "Keycloak Admin API is disabled. Configure APP_KEYCLOAK_ADMIN_ENABLED and service credentials.");
            }
        };
    }
}
