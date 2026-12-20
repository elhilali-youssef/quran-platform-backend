package com.example.quranplatform.common.security.keycloak;

public interface KeycloakAdminClient {
    String createUser(String email, String fullName, boolean platformAdmin);
    String createSelfRegisteredUser(String email, String fullName, String password);
    void setEnabled(String keycloakSubject, boolean enabled);
    void setPlatformAdmin(String keycloakSubject, boolean platformAdmin);
    void sendInvitationActionsEmail(String keycloakSubject);
}
