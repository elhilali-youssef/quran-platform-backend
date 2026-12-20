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
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

public class HttpKeycloakAuthClient implements KeycloakAuthClient {
    private final AppProperties properties;
    private final RestClient restClient;

    public HttpKeycloakAuthClient(AppProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.restClient = RestClient.builder().baseUrl(properties.getKeycloak().getServerUrl()).build();
    }

    @Override
    public TokenSet login(String username, String password) {
        MultiValueMap<String, String> form = baseForm();
        form.add("grant_type", "password");
        form.add("username", username);
        form.add("password", password);
        form.add("scope", "openid");
        return tokenRequest(form, "Invalid email or password.");
    }

    @Override
    public TokenSet refresh(String refreshToken) {
        MultiValueMap<String, String> form = baseForm();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        return tokenRequest(form, "Session expired. Sign in again.");
    }

    @Override
    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        MultiValueMap<String, String> form = baseForm();
        form.add("refresh_token", refreshToken);
        try {
            restClient.post()
                    .uri("/realms/{realm}/protocol/openid-connect/logout", properties.getKeycloak().getRealm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException | ResourceAccessException ignored) {
            // Logout is best-effort; local cookies are cleared by the controller.
        }
    }

    private MultiValueMap<String, String> baseForm() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.getSecurity().getBffClientId());
        form.add("client_secret", properties.getSecurity().getBffClientSecret());
        return form;
    }

    private TokenSet tokenRequest(MultiValueMap<String, String> form, String invalidCredentialsMessage) {
        try {
            JsonNode node = restClient.post()
                    .uri("/realms/{realm}/protocol/openid-connect/token", properties.getKeycloak().getRealm())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
            if (node == null || node.path("access_token").isMissingNode()) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, ErrorCodes.DEPENDENCY_UNAVAILABLE, "Keycloak token response was invalid.");
            }
            String accessToken = node.get("access_token").asText();
            String refreshToken = node.hasNonNull("refresh_token") ? node.get("refresh_token").asText() : null;
            long expiresIn = node.path("expires_in").asLong(900);
            return new TokenSet(accessToken, refreshToken, expiresIn);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 400 || status == 401) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED, invalidCredentialsMessage);
            }
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE,
                    "Keycloak is unavailable (HTTP " + status + ").");
        } catch (ResourceAccessException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE, "Keycloak is unavailable.");
        }
    }
}
