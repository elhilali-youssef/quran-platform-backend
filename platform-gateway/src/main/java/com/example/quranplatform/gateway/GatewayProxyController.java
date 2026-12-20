package com.example.quranplatform.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Servlet edge proxy: forwards /api/v1/** to the owning microservice, preserving auth cookies/headers. */
@RestController
@RequiredArgsConstructor
public class GatewayProxyController {
    private static final Logger log = LoggerFactory.getLogger(GatewayProxyController.class);
    private static final Set<String> HOP_BY_HOP = Set.of("connection", "keep-alive", "proxy-authenticate",
            "proxy-authorization", "te", "trailer", "transfer-encoding", "upgrade", "host", "content-length");
    private static final List<String> FORWARD_REQUEST_HEADERS = List.of(
            HttpHeaders.AUTHORIZATION, HttpHeaders.COOKIE, HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE, HttpHeaders.IF_MATCH, HttpHeaders.IF_NONE_MATCH,
            "X-XSRF-TOKEN", "X-Requested-With", "Origin");

    private final GatewayProperties properties;
    private final GatewayRouteResolver routes;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER)
            .version(HttpClient.Version.HTTP_1_1)
            .build();

    @RequestMapping({"/api/v1", "/api/v1/**"})
    public void proxy(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getRequestURI();
        String baseUrl = routes.resolve(path);
        if (baseUrl == null) {
            writeProblem(response, request, HttpServletResponse.SC_NOT_FOUND, "Not Found", "ROUTE_NOT_FOUND",
                    "No service route matches this API path.");
            return;
        }
        String target = baseUrl.replaceAll("/+$", "") + path;
        if (request.getQueryString() != null && !request.getQueryString().isEmpty()) {
            target += "?" + request.getQueryString();
        }
        String method = request.getMethod();
        byte[] body = readBody(request);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(target))
                .timeout(Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
        for (String header : FORWARD_REQUEST_HEADERS) {
            String value = request.getHeader(header);
            if (value != null && !value.isBlank()) builder.header(header, value);
        }
        String traceId = (String) request.getAttribute(GatewayTraceFilter.TRACE_ATTRIBUTE);
        if (traceId != null) builder.header("X-Trace-Id", traceId);
        String clientIp = request.getRemoteAddr();
        if (clientIp != null) builder.header("X-Forwarded-For", clientIp);
        builder.header("X-Forwarded-Proto", request.getScheme());
        builder.header("X-Forwarded-Host", request.getHeader("Host") == null ? "" : request.getHeader("Host"));

        HttpRequest.BodyPublisher publisher = body.length == 0 || HttpMethod.GET.matches(method)
                || HttpMethod.HEAD.matches(method) || HttpMethod.OPTIONS.matches(method)
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body);
        builder.method(method, publisher);

        try {
            HttpResponse<InputStream> upstream = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            response.setStatus(upstream.statusCode());
            upstream.headers().map().forEach((name, values) -> {
                String lower = name.toLowerCase();
                if (HOP_BY_HOP.contains(lower) || lower.startsWith("access-control-")
                        || lower.equals("x-trace-id")) return;
                if (name.equalsIgnoreCase(HttpHeaders.SET_COOKIE)) {
                    for (String v : values) response.addHeader(HttpHeaders.SET_COOKIE, v);
                } else {
                    for (String v : values) response.addHeader(name, v);
                }
            });
            if (traceId != null) response.setHeader("X-Trace-Id", traceId);
            try (InputStream in = upstream.body()) {
                in.transferTo(response.getOutputStream());
            }
        } catch (HttpTimeoutException ex) {
            log.warn("Gateway timeout proxying {} {}: {}", method, path, ex.getMessage());
            writeProblem(response, request, HttpServletResponse.SC_GATEWAY_TIMEOUT, "Gateway Timeout",
                    "DEPENDENCY_UNAVAILABLE", "The upstream service did not respond in time.");
        } catch (ConnectException ex) {
            log.warn("Gateway connection failure proxying {} {}: {}", method, path, ex.getMessage());
            writeProblem(response, request, HttpServletResponse.SC_BAD_GATEWAY, "Bad Gateway",
                    "DEPENDENCY_UNAVAILABLE", "The upstream service is unavailable.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            writeProblem(response, request, HttpServletResponse.SC_BAD_GATEWAY, "Bad Gateway",
                    "DEPENDENCY_UNAVAILABLE", "The request to the upstream service was interrupted.");
        } catch (IOException ex) {
            if (!response.isCommitted()) {
                log.warn("Gateway I/O failure proxying {} {}: {}", method, path, ex.getMessage());
                writeProblem(response, request, HttpServletResponse.SC_BAD_GATEWAY, "Bad Gateway",
                        "DEPENDENCY_UNAVAILABLE", "The upstream service could not be reached.");
            }
        }
    }

    private byte[] readBody(HttpServletRequest request) throws IOException {
        String method = request.getMethod();
        if (HttpMethod.GET.matches(method) || HttpMethod.HEAD.matches(method) || HttpMethod.OPTIONS.matches(method)) {
            return new byte[0];
        }
        try (InputStream in = request.getInputStream()) {
            return in.readAllBytes();
        }
    }

    private void writeProblem(HttpServletResponse response, HttpServletRequest request, int status, String title,
                              String code, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "https://api.quran-platform.example/problems/" + code.toLowerCase().replace('_', '-'));
        body.put("title", title);
        body.put("status", status);
        body.put("code", code);
        body.put("detail", detail);
        Object trace = request.getAttribute(GatewayTraceFilter.TRACE_ATTRIBUTE);
        if (trace != null) body.put("traceId", trace);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
