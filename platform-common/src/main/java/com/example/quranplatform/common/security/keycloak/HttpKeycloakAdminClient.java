package com.example.quranplatform.common.security.keycloak;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

public class HttpKeycloakAdminClient implements KeycloakAdminClient {
    private final AppProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public HttpKeycloakAdminClient(AppProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().baseUrl(properties.getKeycloak().getServerUrl()).build();
    }

    @Override
    public String createUser(String email, String fullName, boolean platformAdmin) {
        String token = adminToken();
        String[] parts = fullName == null ? new String[]{"", ""} : fullName.trim().split("\\s+", 2);
        Map<String, Object> body = Map.of(
                "username", email,
                "email", email,
                "firstName", parts[0],
                "lastName", parts.length > 1 ? parts[1] : "-",
                "enabled", true,
                "emailVerified", false,
                "requiredActions", List.of("UPDATE_PASSWORD"));
        try {
            var response = restClient.post()
                    .uri("/admin/realms/{realm}/users", properties.getKeycloak().getRealm())
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().toBodilessEntity();
            String location = response.getHeaders().getLocation() == null ? null : response.getHeaders().getLocation().toString();
            String userId = location == null ? null : location.substring(location.lastIndexOf('/') + 1);
            if (userId == null || userId.isBlank()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, ErrorCodes.DEPENDENCY_UNAVAILABLE, "Keycloak did not return the created user id.");
            }
            if (platformAdmin) setPlatformAdmin(userId, true);
            return userId;
        } catch (RestClientResponseException e) {
            throw translate("Unable to create Keycloak user", e);
        }
    }

    @Override
    public String createSelfRegisteredUser(String email, String fullName, String password) {
        String token = adminToken();
        String[] parts = fullName == null ? new String[]{"", ""} : fullName.trim().split("\\s+", 2);
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("username", email);
        body.put("email", email);
        body.put("firstName", parts[0]);
        body.put("lastName", parts.length > 1 ? parts[1] : "-");
        body.put("enabled", true);
        body.put("emailVerified", true);
        body.put("credentials", List.of(Map.of("type", "password", "value", password, "temporary", false)));
        try {
            var response = restClient.post()
                    .uri("/admin/realms/{realm}/users", properties.getKeycloak().getRealm())
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().toBodilessEntity();
            String location = response.getHeaders().getLocation() == null ? null : response.getHeaders().getLocation().toString();
            String userId = location == null ? null : location.substring(location.lastIndexOf('/') + 1);
            if (userId == null || userId.isBlank()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, ErrorCodes.DEPENDENCY_UNAVAILABLE, "Keycloak did not return the created user id.");
            }
            return userId;
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 409) {
                throw new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT, "An account with this email already exists.");
            }
            throw translate("Unable to register Keycloak user", e);
        }
    }

    @Override
    public void setEnabled(String keycloakSubject, boolean enabled) {
        String token = adminToken();
        try {
            restClient.put()
                    .uri("/admin/realms/{realm}/users/{id}", properties.getKeycloak().getRealm(), keycloakSubject)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("enabled", enabled))
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw translate("Unable to update Keycloak user status", e);
        }
    }

    @Override
    public void setPlatformAdmin(String keycloakSubject, boolean platformAdmin) {
        String token = adminToken();
        String realm = properties.getKeycloak().getRealm();
        try {
            JsonNode role = restClient.get()
                    .uri("/admin/realms/{realm}/roles/PLATFORM_ADMIN", realm)
                    .header("Authorization", "Bearer " + token)
                    .retrieve().body(JsonNode.class);
            Map<String, Object> roleRepresentation = objectMapper.convertValue(role, Map.class);
            String method = platformAdmin ? "role-mappings/realm" : "role-mappings/realm"; // POST adds, DELETE removes
            var spec = restClient.method(platformAdmin ? org.springframework.http.HttpMethod.POST : org.springframework.http.HttpMethod.DELETE)
                    .uri("/admin/realms/{realm}/users/{id}/" + method, realm, keycloakSubject)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON);
            if (platformAdmin) spec.body(List.of(roleRepresentation)).retrieve().toBodilessEntity();
            else spec.body(List.of(roleRepresentation)).retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            // Keycloak role must be created in the realm configuration.
            throw translate("Unable to update Keycloak realm role", e);
        }
    }

    @Override
    public void sendInvitationActionsEmail(String keycloakSubject) {
        String token = adminToken();
        try {
            restClient.put()
                    .uri("/admin/realms/{realm}/users/{id}/execute-actions-email", properties.getKeycloak().getRealm(), keycloakSubject)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of("UPDATE_PASSWORD", "VERIFY_EMAIL"))
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw translate("Unable to send invitation email", e);
        }
    }

    private String adminToken() {
        var kc = properties.getKeycloak();
        if (!kc.isAdminEnabled() || kc.getClientSecret() == null || kc.getClientSecret().isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.FEATURE_DISABLED, "Keycloak admin integration is not configured.");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", kc.getClientId());
        form.add("client_secret", kc.getClientSecret());
        try {
            JsonNode node = restClient.post()
                    .uri("/realms/{realm}/protocol/openid-connect/token", kc.getRealm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve().body(JsonNode.class);
            if (node == null || node.path("access_token").isMissingNode()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, ErrorCodes.DEPENDENCY_UNAVAILABLE, "Keycloak token response was invalid.");
            }
            return node.get("access_token").asText();
        } catch (RestClientResponseException e) {
            throw translate("Unable to authenticate to Keycloak Admin API", e);
        }
    }

    private ApiException translate(String context, RestClientResponseException e) {
        int status = e.getStatusCode().value();
        HttpStatus mapped = status >= 400 && status < 500 ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
        return new ApiException(mapped, ErrorCodes.DEPENDENCY_UNAVAILABLE, context + " (Keycloak HTTP " + status + ").");
    }
}
