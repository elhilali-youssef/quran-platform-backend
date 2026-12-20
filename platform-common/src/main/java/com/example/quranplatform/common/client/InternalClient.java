package com.example.quranplatform.common.client;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Small synchronous HTTP client for service-to-service calls.
 * All internal endpoints require the shared X-Internal-Api-Key header and are blocked at the gateway.
 * Includes connect/read timeouts, bounded retries for transient failures and a simple circuit breaker.
 */
@Component
public class InternalClient {
    private static final Logger log = LoggerFactory.getLogger(InternalClient.class);
    private static final String INTERNAL_KEY_HEADER = "X-Internal-Api-Key";

    private final AppProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Map<String, CircuitState> circuits = new ConcurrentHashMap<>();

    public InternalClient(AppProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getClients().getConnectTimeoutMs());
        factory.setReadTimeout(properties.getClients().getReadTimeoutMs());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public <T> T get(String baseUrl, String path, Class<T> responseType) {
        return execute("GET " + path, baseUrl, () -> restClient.get().uri(baseUrl + path)
                .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                .accept(MediaType.APPLICATION_JSON).retrieve().body(responseType));
    }

    public JsonNode getJson(String baseUrl, String path) {
        String body = execute("GET " + path, baseUrl, () -> restClient.get().uri(baseUrl + path)
                .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                .accept(MediaType.APPLICATION_JSON).retrieve().body(String.class));
        return readTree(body);
    }

    public <T> T post(String baseUrl, String path, Object body, Class<T> responseType) {
        return execute("POST " + path, baseUrl, () -> restClient.post().uri(baseUrl + path)
                .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(responseType));
    }

    public JsonNode postJson(String baseUrl, String path, Object body) {
        String response = execute("POST " + path, baseUrl, () -> restClient.post().uri(baseUrl + path)
                .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(String.class));
        return readTree(response);
    }

    public <T> T put(String baseUrl, String path, Object body, Class<T> responseType) {
        return execute("PUT " + path, baseUrl, () -> restClient.put().uri(baseUrl + path)
                .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(responseType));
    }

    public <T> T patch(String baseUrl, String path, Object body, Class<T> responseType) {
        return execute("PATCH " + path, baseUrl, () -> restClient.patch().uri(baseUrl + path)
                .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                .contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(responseType));
    }

    public void delete(String baseUrl, String path) {
        execute("DELETE " + path, baseUrl, () -> {
            restClient.delete().uri(baseUrl + path)
                    .header(INTERNAL_KEY_HEADER, properties.getClients().getInternalApiKey())
                    .retrieve().toBodilessEntity();
            return null;
        });
    }

    public <T> T execute(String operation, String baseUrl, Supplier<T> call) {
        CircuitState circuit = circuits.computeIfAbsent(baseUrl, k -> new CircuitState());
        int maxAttempts = Math.max(1, properties.getClients().getMaxRetries() + 1);
        int threshold = Math.max(1, properties.getClients().getCircuitFailureThreshold());
        long openMs = Math.max(1L, properties.getClients().getCircuitOpenMs());
        RuntimeException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (circuit.isOpen()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE,
                        "Dependency is temporarily unavailable (circuit open) for " + operation + ".");
            }
            try {
                T result = call.get();
                circuit.success();
                return result;
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                if (status >= 400 && status < 500) {
                    throw translate(e);
                }
                last = translate(e);
                circuit.failure(threshold, openMs);
                if (attempt < maxAttempts) {
                    sleep(attempt * 100L);
                    continue;
                }
            } catch (RuntimeException e) {
                if (e instanceof ApiException api && api.getStatus().is4xxClientError()) throw api;
                last = e;
                circuit.failure(threshold, openMs);
                if (attempt < maxAttempts) {
                    sleep(attempt * 100L);
                    continue;
                }
            }
        }
        throw last instanceof ApiException api ? api
                : new ApiException(HttpStatus.SERVICE_UNAVAILABLE, ErrorCodes.DEPENDENCY_UNAVAILABLE,
                "Dependency call failed: " + operation + ".");
    }

    public ApiException translate(RestClientResponseException e) {
        HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
        if (status == null) status = HttpStatus.BAD_GATEWAY;
        try {
            JsonNode node = objectMapper.readTree(e.getResponseBodyAsString());
            String code = node.path("code").asText(ErrorCodes.DEPENDENCY_UNAVAILABLE);
            String detail = node.path("detail").asText("Downstream service rejected the request.");
            return new ApiException(status, code, detail);
        } catch (Exception ex) {
            return new ApiException(status, status.is4xxClientError() ? ErrorCodes.VALIDATION_FAILED : ErrorCodes.DEPENDENCY_UNAVAILABLE,
                    "Downstream service error (" + status.value() + ")");
        }
    }

    private JsonNode readTree(String body) {
        try {
            return body == null || body.isBlank() ? objectMapper.nullNode() : objectMapper.readTree(body);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, ErrorCodes.DEPENDENCY_UNAVAILABLE, "Invalid response from internal service.");
        }
    }

    private void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static final class CircuitState {
        private int consecutiveFailures;
        private Instant openUntil = Instant.EPOCH;
        void success() { consecutiveFailures = 0; openUntil = Instant.EPOCH; }
        void failure(int threshold, long openMs) {
            consecutiveFailures++;
            if (consecutiveFailures >= threshold) {
                openUntil = Instant.now().plusMillis(openMs);
            }
        }
        boolean isOpen() { return Instant.now().isBefore(openUntil); }
    }
}
