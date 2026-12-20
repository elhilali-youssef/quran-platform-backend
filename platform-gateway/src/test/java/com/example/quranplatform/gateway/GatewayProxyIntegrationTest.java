package com.example.quranplatform.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = GatewayApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"gateway.request-timeout-seconds=5"})
class GatewayProxyIntegrationTest {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpServer STUB = startStub();
    private static final AtomicInteger STUB_CALLS = new AtomicInteger();
    private static final Map<String, String> LAST = new ConcurrentHashMap<>();

    @LocalServerPort int port;
    @Autowired GatewayProperties properties;
    @Autowired GatewayRouteResolver routes;

    @DynamicPropertySource
    static void gatewayProps(DynamicPropertyRegistry registry) {
        String base = "http://127.0.0.1:" + STUB.getAddress().getPort();
        registry.add("gateway.clients.access-url", () -> base);
        registry.add("gateway.clients.quran-url", () -> base);
        registry.add("gateway.clients.classroom-url", () -> base);
        registry.add("gateway.clients.learning-url", () -> base);
        registry.add("gateway.clients.notification-url", () -> base);
        registry.add("gateway.clients.reporting-url", () -> base);
        registry.add("gateway.clients.admin-url", () -> base);
    }

    @BeforeEach
    void resetStub() {
        STUB_CALLS.set(0);
        LAST.clear();
    }

    @AfterAll
    static void stopStub() {
        STUB.stop(0);
    }

    @Test
    void forwardsMethodPathQueryBodyCookiesAuthCsrfTraceAndReturnsAllSetCookies() throws Exception {
        String body = "{\"email\":\"student@example.test\",\"password\":\"secret\"}";
        java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/auth/login?redirect=%2Fdashboard"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer test-token")
                .header("Cookie", "qp_access=abc; qp_refresh=def")
                .header("X-XSRF-TOKEN", "csrf-123")
                .header("X-Trace-Id", "trace-integration-1")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().allValues("set-cookie"))
                .containsExactlyInAnyOrder("qp_access=new-access; Path=/api; HttpOnly; SameSite=Lax",
                        "qp_refresh=new-refresh; Path=/api; HttpOnly; SameSite=Lax");
        assertThat(response.headers().firstValue("X-Trace-Id")).contains("trace-integration-1");
        assertThat(response.headers().firstValue("X-Upstream")).contains("stub");
        assertThat(STUB_CALLS.get()).isEqualTo(1);
        assertThat(LAST.get("method")).isEqualTo("POST");
        assertThat(LAST.get("path")).isEqualTo("/api/v1/auth/login");
        assertThat(LAST.get("query")).isEqualTo("redirect=%2Fdashboard");
        assertThat(LAST.get("body")).isEqualTo(body);
        assertThat(LAST.get("authorization")).isEqualTo("Bearer test-token");
        assertThat(LAST.get("cookie")).isEqualTo("qp_access=abc; qp_refresh=def");
        assertThat(LAST.get("xsrf")).isEqualTo("csrf-123");
        assertThat(LAST.get("trace")).isEqualTo("trace-integration-1");
    }

    @Test
    void blocksInternalPathsAtTheEdgeWithoutCallingUpstream() throws Exception {
        java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/internal/v1/users/resolve"))
                .header("X-Internal-Api-Key", "dev-internal-api-key-change-me")
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(v -> assertThat(v).startsWith("application/problem+json"));
        JsonNode json = MAPPER.readTree(response.body());
        assertThat(json.path("status").asInt()).isEqualTo(403);
        assertThat(json.path("code").asText()).isEqualTo("FORBIDDEN");
        assertThat(STUB_CALLS.get()).isZero();
    }

    @Test
    void unknownRouteReturnsRfc9457NotFound() throws Exception {
        java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/not-a-real-resource"))
                .GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(v -> assertThat(v).startsWith("application/problem+json"));
        JsonNode json = MAPPER.readTree(response.body());
        assertThat(json.path("code").asText()).isEqualTo("ROUTE_NOT_FOUND");
        assertThat(json.path("traceId").asText()).isNotBlank();
        assertThat(response.headers().firstValue("X-Trace-Id")).isPresent();
        assertThat(STUB_CALLS.get()).isZero();
    }

    @Test
    void unavailableUpstreamReturnsBadGatewayProblem() throws Exception {
        GatewayProperties unreachable = new GatewayProperties();
        unreachable.getClients().setQuranUrl("http://127.0.0.1:1");
        GatewayProxyController controller = new GatewayProxyController(unreachable,
                new GatewayRouteResolver(unreachable), new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/quran/editions");
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.proxy(request, response);

        assertThat(response.getStatus()).isEqualTo(502);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        JsonNode json = MAPPER.readTree(response.getContentAsByteArray());
        assertThat(json.path("code").asText()).isEqualTo("DEPENDENCY_UNAVAILABLE");
        assertThat(json.path("status").asInt()).isEqualTo(502);
    }

    @Test
    void routeTableCoversEveryServiceSurface() {
        String a = properties.getClients().getAccessUrl();
        String q = properties.getClients().getQuranUrl();
        String c = properties.getClients().getClassroomUrl();
        String l = properties.getClients().getLearningUrl();
        String n = properties.getClients().getNotificationUrl();
        String r = properties.getClients().getReportingUrl();
        String ad = properties.getClients().getAdminUrl();

        assertThat(routes.resolve("/api/v1/auth/login")).isEqualTo(a);
        assertThat(routes.resolve("/api/v1/users/me")).isEqualTo(a);
        assertThat(routes.resolve("/api/v1/admin/users/123/status")).isEqualTo(a);
        assertThat(routes.resolve("/api/v1/groups/123")).isEqualTo(a);
        assertThat(routes.resolve("/api/v1/groups/123/members")).isEqualTo(a);

        assertThat(routes.resolve("/api/v1/quran/editions")).isEqualTo(q);
        assertThat(routes.resolve("/api/v1/quran/audio/resolve")).isEqualTo(q);
        assertThat(routes.resolve("/api/v1/admin/quran/imports")).isEqualTo(q);
        assertThat(routes.resolve("/api/v1/users/me/quran/reading-position")).isEqualTo(q);

        assertThat(routes.resolve("/api/v1/groups/123/schedules")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/groups/123/sessions")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/groups/123/attendance")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/groups/123/absence-followups/scan")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/sessions/123/workspace")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/sessions/123/attendance")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/sessions/123/verse-activities")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/students/me/verse-activities")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/verse-activities/1")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/attendance/1")).isEqualTo(c);
        assertThat(routes.resolve("/api/v1/schedules/1")).isEqualTo(c);

        assertThat(routes.resolve("/api/v1/groups/123/courses")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/course-templates")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/courses/1/versions")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/sessions/123/assignments")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/sessions/123/blackboards")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/sessions/123/corrections")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/students/me/assignments")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/students/me/corrections")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/students/1/corrections")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/assignments/1")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/submissions/1/review")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/blackboards/1")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/blackboard-pages/1")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/lessons/1/blocks")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/resources/1")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/tajweed-rules")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/admin/tajweed-rules/1")).isEqualTo(l);
        assertThat(routes.resolve("/api/v1/storage/local/download")).isEqualTo(l);

        assertThat(routes.resolve("/api/v1/notifications")).isEqualTo(n);
        assertThat(routes.resolve("/api/v1/notifications/1/read")).isEqualTo(n);
        assertThat(routes.resolve("/api/v1/users/me/notification-preferences")).isEqualTo(n);

        assertThat(routes.resolve("/api/v1/reports/me")).isEqualTo(r);
        assertThat(routes.resolve("/api/v1/reports/admin")).isEqualTo(r);
        assertThat(routes.resolve("/api/v1/admin/audit-events")).isEqualTo(ad);
        assertThat(routes.resolve("/api/v1/admin/outbox/events")).isEqualTo(ad);
        assertThat(routes.resolve("/api/v1/admin/outbox/summary")).isEqualTo(ad);

        assertThat(routes.resolve("/internal/v1/users/resolve")).isNull();
        assertThat(routes.resolve("/api/v1/unknown")).isNull();
    }

    private static HttpServer startStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool(r -> {
                Thread t = new Thread(r, "gateway-test-stub");
                t.setDaemon(true);
                return t;
            }));
            server.createContext("/", GatewayProxyIntegrationTest::handleStub);
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException("Could not start stub upstream", e);
        }
    }

    private static void handleStub(HttpExchange exchange) throws IOException {
        STUB_CALLS.incrementAndGet();
        byte[] requestBody = exchange.getRequestBody().readAllBytes();
        LAST.put("method", exchange.getRequestMethod());
        LAST.put("path", exchange.getRequestURI().getPath());
        LAST.put("query", exchange.getRequestURI().getRawQuery() == null ? "" : exchange.getRequestURI().getRawQuery());
        LAST.put("body", new String(requestBody, StandardCharsets.UTF_8));
        LAST.put("authorization", header(exchange, "Authorization"));
        LAST.put("cookie", header(exchange, "Cookie"));
        LAST.put("xsrf", header(exchange, "X-XSRF-TOKEN"));
        LAST.put("trace", header(exchange, "X-Trace-Id"));

        byte[] responseBody;
        try {
            responseBody = MAPPER.writeValueAsBytes(Map.of(
                    "method", LAST.get("method"),
                    "path", LAST.get("path"),
                    "query", LAST.get("query")));
        } catch (Exception e) {
            responseBody = "{}".getBytes(StandardCharsets.UTF_8);
        }
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.getResponseHeaders().add("X-Upstream", "stub");
        exchange.getResponseHeaders().add("Set-Cookie", "qp_access=new-access; Path=/api; HttpOnly; SameSite=Lax");
        exchange.getResponseHeaders().add("Set-Cookie", "qp_refresh=new-refresh; Path=/api; HttpOnly; SameSite=Lax");
        exchange.sendResponseHeaders(200, responseBody.length);
        exchange.getResponseBody().write(responseBody);
        exchange.close();
    }

    private static String header(HttpExchange exchange, String name) {
        List<String> values = exchange.getRequestHeaders().get(name);
        return values == null || values.isEmpty() ? "" : String.join(",", values);
    }
}
