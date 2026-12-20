package com.example.quranplatform.common.client;

import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.error.ApiException;
import com.example.quranplatform.common.error.ErrorCodes;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InternalClientTest {
    private HttpServer server;
    private String baseUrl;
    private AppProperties properties;
    private InternalClient client;
    private final AtomicInteger flakyCalls = new AtomicInteger();
    private final AtomicInteger downCalls = new AtomicInteger();
    private final AtomicInteger clientErrorCalls = new AtomicInteger();
    private final AtomicReference<String> receivedKey = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", exchange -> {
            receivedKey.set(exchange.getRequestHeaders().getFirst("X-Internal-Api-Key"));
            respond(exchange, 200, "true");
        });
        server.createContext("/flaky", exchange -> {
            int n = flakyCalls.incrementAndGet();
            respond(exchange, n == 1 ? 503 : 200, n == 1 ? "{\"code\":\"DEPENDENCY_UNAVAILABLE\",\"detail\":\"busy\"}" : "true");
        });
        server.createContext("/down", exchange -> {
            downCalls.incrementAndGet();
            respond(exchange, 500, "not json");
        });
        server.createContext("/client-error", exchange -> {
            clientErrorCalls.incrementAndGet();
            respond(exchange, 400, "{\"code\":\"VALIDATION_FAILED\",\"detail\":\"bad input\"}");
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

        properties = new AppProperties();
        properties.getClients().setInternalApiKey("test-internal-key");
        properties.getClients().setMaxRetries(1);
        properties.getClients().setCircuitFailureThreshold(2);
        properties.getClients().setCircuitOpenMs(200);
        client = new InternalClient(properties, new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void sendsInternalKeyParsesJsonAndRetriesTransientFailures() {
        var ok = client.get(baseUrl, "/ok", Boolean.class);
        assertThat(ok).isTrue();
        assertThat(receivedKey.get()).isEqualTo("test-internal-key");

        var result = client.get(baseUrl, "/flaky", Boolean.class);
        assertThat(result).isTrue();
        assertThat(flakyCalls.get()).isEqualTo(2);
    }

    @Test
    void doesNotRetryClientErrorsAndPreservesProblemCode() {
        assertThatThrownBy(() -> client.get(baseUrl, "/client-error", Boolean.class))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(api.getCode()).isEqualTo(ErrorCodes.VALIDATION_FAILED);
                    assertThat(api.getMessage()).contains("bad input");
                });
        assertThat(clientErrorCalls.get()).isEqualTo(1);
    }

    @Test
    void opensCircuitAfterConsecutiveFailuresAndRecoversAfterCooldown() throws Exception {
        assertThatThrownBy(() -> client.get(baseUrl, "/down", Boolean.class))
                .isInstanceOf(ApiException.class);
        assertThat(downCalls.get()).isEqualTo(2);

        // Threshold 2 is reached after the two failed attempts above: the next call fails fast.
        assertThatThrownBy(() -> client.get(baseUrl, "/down", Boolean.class))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
                    assertThat(api.getCode()).isEqualTo(ErrorCodes.DEPENDENCY_UNAVAILABLE);
                    assertThat(api.getMessage()).contains("circuit open");
                });
        assertThat(downCalls.get()).isEqualTo(2);

        Thread.sleep(250);
        // Once the open window passes, calls are allowed again and success resets the breaker.
        assertThat(client.get(baseUrl, "/ok", Boolean.class)).isTrue();
        assertThat(client.get(baseUrl, "/ok", Boolean.class)).isTrue();
    }
}
