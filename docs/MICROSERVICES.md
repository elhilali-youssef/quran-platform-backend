# Microservices Architecture Decisions

The backend was refactored from a single Spring Boot monolith into a 15-module Maven reactor
with seven deployable services and an edge gateway. This document records the boundaries and
operating rules. Product decisions remain in [`OPEN_DECISIONS.md`](OPEN_DECISIONS.md).

## Module graph

| Module | Responsibility |
|---|---|
| `platform-common` | Shared configuration (`AppProperties`, OpenAPI, SecurityConfig, RFC 9457 errors, internal API key filter), `InternalClient` (timeouts, one retry, in-process circuit breaker), shared DTO records, domain event types, storage abstraction, Keycloak admin client boundary, `RemoteCurrentUserServiceImpl`. |
| `platform-data` | `BaseEntity`, audit entity/service/controller, outbox entity/service/worker, `NotificationEventRelay`, `AuditOutboxInternalController`, `AdminInternalClient`. Every service depends on it for audit/outbox persistence. |
| `access-api` / `access-service` | Users, identity provisioning, Keycloak BFF auth, groups, memberships, substitutes, group access policy, admin users. Owns `quran_access`. |
| `quran-api` / `quran-service` | Quran editions, ayahs, pages/regions, search/resolve, reading positions, reciters/audio catalogs and playback plans, dataset import/publish. Owns `quran_quran`. |
| `learning-api` / `learning-service` | Courses/templates/versions, modules/lessons/20 block types/quizzes/progress/notes/bookmarks/exports, blackboards, resources/local signed storage, Tajweed rules, recitation corrections/submissions, assignments/submissions. Owns `quran_learning`. |
| `classroom-api` / `classroom-service` | Schedules/session generation, sessions/workspace/history/summaries, attendance/finalization/exports, absence follow-ups, verse activities. Owns `quran_classroom`. |
| `notification-api` / `notification-service` | Notification inbox, preferences, delivery attempts, event consumer, reminder job. Owns `quran_notification`. |
| `reporting-service` | Aggregated student/teacher/responsible/group/admin reports built only from internal clients. Owns `quran_reporting` (no domain tables). |
| `admin-service` | Audit/outbox listing, summary and retry delegating to `AdminInternalClient`; admin retries over `/api/v1/admin/**`. Owns `quran_admin` (no domain tables). |
| `platform-gateway` | Servlet edge proxy on port 8080: static route table, forwards `/api/v1/**` preserving cookies/headers/body/query and multiple `Set-Cookie`, blocks `/internal/**`, owns CORS and trace ids, maps upstream failures to RFC 9457. |

Each `*-api` module holds only the public DTOs, internal DTO records and internal HTTP client
interfaces needed by other services; the matching `*-service` holds controllers, services,
repositories and entities. The Maven reactor is acyclic. Runtime call cycles (e.g. classroom
needs access data while access returns group info) go through HTTP clients, not Maven
dependencies.

## Database ownership and cross-service reads

- One PostgreSQL database per service; each service runs only its own Liquibase changelog and
  Hibernate validates only the entities in that service's classpath. No service injects
  another service's repository or entity.
- `audit_events` and `outbox_events` exist in every service database via `platform-data` so
  business writes and audit/outbox inserts share a local transaction. `admin-service` and
  `reporting-service` aggregate through internal HTTP endpoints.
- Cross-service data needed to render a response is fetched through `InternalClient` using
  service-owned internal APIs under `/internal/v1/**`.

## Internal communication and failure handling

- Every `/internal/**` endpoint is guarded by `InternalApiKeyFilter`, which requires the
  shared `X-Internal-Api-Key` (`APP_INTERNAL_API_KEY`). The gateway always rejects
  `/internal/**` with `403 FORBIDDEN` and never routes it.
- `InternalClient` uses JDK `java.net.http.HttpClient` with connect/read timeouts, one retry
  for 5xx/transport failures, no retry for 4xx, translation of downstream Problem Details to
  `ApiException`, and a simple per-base-URL circuit breaker
  (`circuit-failure-threshold`, `circuit-open-ms`) that fails fast with
  `503 DEPENDENCY_UNAVAILABLE`.
- Cross-service identity resolution: `RemoteCurrentUserServiceImpl` (in `platform-common`)
  resolves the JWT subject through access-service `POST /internal/v1/users/resolve` and caches
  the result per request/principal. access-service keeps a local `CurrentUserServiceImpl`.
- No Spring Cloud, Eureka, Kafka, RabbitMQ, Feign, WebFlux or Resilience4j is used, to keep
  the dependency set buildable offline; routing is a static gateway route table and service
  discovery is environment-driven base URLs.

## Events and relay

- Domain writes append to the local `outbox_events` table in the same transaction.
- `OutboxWorker` in each service processes due `PENDING` rows with exponential backoff (max 8
  attempts → `FAILED`).
- In non-notification services, `NotificationEventRelay` (enabled when
  `app.clients.events-relay-enabled=true`, default true) POSTs supported domain events to
  notification-service `POST /internal/v1/events`. Delivery is at-least-once; notification
  creation remains idempotent by event key + recipient.
- notification-service sets `app.clients.events-relay-enabled=false` so it does not relay back
  to itself. Its own outbox (reminder job events) is consumed locally by
  `NotificationOutboxHandler`; relayed events are handled by `NotificationInternalController`
  through the same handler.
- Reminder job in notification-service reads upcoming sessions/assignments/verse deadlines
  via classroom/learning internal APIs and writes deterministic idempotency keys.

## Authentication and edge

- Gateway is a plain Spring MVC application without persistence. It does not validate JWTs
  itself: it forwards `Authorization`, cookies (`qp_access`, `qp_refresh`, `XSRF-TOKEN`,
  `X-XSRF-TOKEN`), client headers and trace ids to the owning service, and returns upstream
  `Set-Cookie` headers individually.
- Each service independently validates JWT issuer/audience or the BFF cookie session and
  enforces group/record authorization. Access-service owns `/api/v1/auth/*` and login/refresh
  cookie issuance; other services use access-service internal resolution (and, for services
  that need auth-specific checks, access internal APIs).
- Gateway owns CORS (allowed origins from `gateway.cors-allowed-origins` /
  `APP_CORS_ALLOWED_ORIGINS`) and strips upstream `access-control-*` headers so browsers see a
  single consistent policy. Upstream services still have their own CORS config for direct
  port access.
- `gateway.clients.*` / `*_SERVICE_URL` override service base URLs; defaults are
  `http://localhost:8101..8107`. Gateway returns RFC 9457 errors for unknown routes
  (`404 ROUTE_NOT_FOUND`), unavailable upstreams (`502 DEPENDENCY_UNAVAILABLE`) and timeouts
  (`504 DEPENDENCY_UNAVAILABLE`).

## Local storage boundaries

Local object storage is per service instance (`APP_STORAGE_LOCAL_PATH`). In Docker Compose,
quran-service, classroom-service and learning-service each mount their own named data volume;
learning-service stores uploaded resources, blackboard exports and course exports, while
classroom-service stores attendance exports. Services never read another service's filesystem
path. S3-compatible storage remains a shared private bucket boundary when configured.

## Known trade-offs

- No distributed transaction: consistency across services is eventual through the outbox relay
  and idempotent handlers; operations requiring immediate cross-service reads use synchronous
  internal calls.
- Internal API key is a single shared secret; production should rotate it through a secret
  manager and restrict network exposure to the service mesh/network policy.
- The circuit breaker is in-process and per instance (no shared state), matching the offline
  dependency constraint.
- Gateway is a request-forwarding proxy, not a service-discovery/load-balancing control plane;
  run one gateway per environment or put a load balancer in front of gateway replicas.
