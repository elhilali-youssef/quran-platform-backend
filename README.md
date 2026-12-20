# Quran & Tajweed Learning Platform — Backend (MVP)

Spring Boot 3 / Java 21 microservice backend (Maven multi-module reactor) for managing Quran and Tajweed learning
groups: memberships, schedules and sessions, a session workspace read model, Quran reader
provider architecture, audio metadata/playback plans, courses with a 20-type lesson block
registry, private resources, interactive blackboard versioning, recitation corrections,
assignments, verse activities, attendance with absence follow-up, notifications, reports,
and administration.

### Services and modules

| Module | Port | Database | Responsibility |
|---|---|---|---|
| `platform-gateway` | 8080 | - | Edge proxy for `/api/v1/**`, blocks `/internal/**`, CORS, trace id |
| `access-service` | 8101 | `quran_access` | Authentication (BFF cookies), users, groups, memberships |
| `quran-service` | 8102 | `quran_quran` | Quran editions, Mus'haf pages, audio metadata, reading positions |
| `classroom-service` | 8103 | `quran_classroom` | Schedules, sessions, attendance, verse activities |
| `learning-service` | 8104 | `quran_learning` | Courses, lessons, assignments, corrections, resources, blackboard |
| `notification-service` | 8105 | `quran_notification` | Notifications, preferences, delivery attempts |
| `reporting-service` | 8106 | `quran_reporting` | Reports and dashboards |
| `admin-service` | 8107 | `quran_admin` | Audit events and outbox operations |
| `platform-common` | - | - | Shared config, security, storage, HTTP clients, error handling |
| `platform-data` | - | - | Shared audit and outbox entities/services |
| `*-api` modules | - | - | Shared DTOs and internal HTTP client contracts for each service |

Services call each other only through `/internal/v1/**` endpoints protected by
`APP_INTERNAL_API_KEY`. The gateway never exposes `/internal/**`. Each service owns its own
PostgreSQL database and Liquibase changelog (`<service>/src/main/resources/db/changelog/`).
Domain events are written to a service-local outbox and relayed to `notification-service`
over internal HTTP.

> **Quran content status:** no Quranic text is committed to the repository. At startup the app
> auto-imports the free **KFGQPC Uthmanic Warsh v2.1** dataset (6,214 ayahs, 604 pages) from the
> quran.ws mirror, verifies the official SHA-256, and publishes it as `kfgqpc-warsh-v2-1`. The
> King Fahd Glorious Quran Printing Complex permits free use of its digital Mushaf in websites
> and software (see [`docs/quran-source-assessment.md`](docs/quran-source-assessment.md)). The
> repository also ships a clearly labelled **synthetic, non-Quran** test provider, disabled by
> default. Free Warsh recitation audio is auto-seeded from EveryAyah.com for three reciters
> (Sheikh Abdul Basit, Sheikh Ibrahim Al-Dosary and Sheikh Yassin Al-Jazaery, per-ayah MP3)
> with reciter-specific attribution; it is **non-commercial only** (credit reciter and
> EveryAyah.com, link back, no alteration). Abdul Basit is seeded for 112 surahs and skips 26
> and 67 because EveryAyah numbering differs from Warsh. The other two folders use Hafs
> numbering and map Warsh ayahs 1:1 through a bundled map derived from quran-ws/quran-text
> (CC BY 4.0), seeding 6,019 ayahs across 113 surahs in contiguous playable runs; 195 split,
> merged, shifted or unnumbered ayahs are skipped and reported as `missingAyahs`.

## Tech stack

- Java 21, Spring Boot 3.3.5, Maven
- PostgreSQL 16 + Spring Data JPA (`ddl-auto=validate`) + Liquibase
- Spring Security OAuth2 Resource Server with **Keycloak** (no local password store)
- S3-compatible private object storage (AWS SDK v2) with a local signed-URL storage adapter
  for development; short-lived HMAC-signed upload/download tokens
- Transactional outbox + scheduled workers (session generation, reminders, absence scan,
  upload cleanup/rescan, course export, blackboard preview/export, outbox dispatch)
- springdoc OpenAPI 3, RFC 9457 Problem Details with stable error codes
- OpenPDF (PDF course export with Arabic Unicode font fallback) and Apache POI XSLF
  (editable PPTX export), Java2D blackboard PNG rendering
- MapStruct (Spring component model) for entity → DTO mapping with compile-time checks
- JUnit 5, MockMvc, embedded PostgreSQL for integration tests

## Quick start (local development)

Prerequisites: Java 21, Maven 3.9+, and Docker (for PostgreSQL, Keycloak, MinIO). If Docker
is unavailable, use any local PostgreSQL 16 instance with the same credentials as
`.env.example`.

Option A — everything in Docker (PostgreSQL, Keycloak, MinIO, all services and the gateway on `http://localhost:8080`):

```bash
cp .env.example .env
docker compose up -d --build
cd frontend && npm start
```

If the image build runs out of memory on a small machine, build one service at a time:
`COMPOSE_PARALLEL_LIMIT=1 docker compose up -d --build`.

The compose stack builds one image per service from the root `Dockerfile` with
`--build-arg SERVICE=<module>` (for example `SERVICE=access-service`). Each service also has a
host port (`8101`–`8107`) and the gateway exposes `http://localhost:8080`. On first startup
`infra/postgres/init-databases.sql` creates the seven service databases (`quran_access`,
`quran_quran`, `quran_learning`, `quran_classroom`, `quran_notification`, `quran_reporting`,
`quran_admin`). If you have an old `postgres-data` volume without these databases, create
them manually:

```bash
docker compose exec postgres psql -U quran_platform -d postgres -c "CREATE DATABASE quran_access;" # repeat for the other databases
```

or reset the local volume with `docker compose down -v` (deletes local dev data).

Option B — infrastructure in Docker and the services on the host:

```bash
cp .env.example .env
docker compose up -d postgres keycloak minio minio-init
mvn -DskipTests package
java -jar platform-gateway/target/platform-gateway-*.jar             # http://localhost:8080
java -jar access-service/target/access-service-*.jar                # 8101
java -jar quran-service/target/quran-service-*.jar                  # 8102
java -jar classroom-service/target/classroom-service-*.jar          # 8103
java -jar learning-service/target/learning-service-*.jar            # 8104
java -jar notification-service/target/notification-service-*.jar    # 8105
java -jar reporting-service/target/reporting-service-*.jar          # 8106
java -jar admin-service/target/admin-service-*.jar                  # 8107
```

The host databases must exist (`quran_access`, `quran_quran`, `quran_learning`,
`quran_classroom`, `quran_notification`, `quran_reporting`, `quran_admin`). If you changed
values in `.env`, export those environment variables before starting the Java processes;
defaults match the local development values in `.env.example`.

If port `8080` is already in use, stop the other process first (for example an old monolith
container or another process bound to `8080`). Only the gateway uses port 8080.

Adminer is included as a database web UI: `http://localhost:8082`. Log in with system
`PostgreSQL`, server `postgres`, user `quran_platform`, password `quran_platform_dev_password`,
and choose a service database (`quran_access`, `quran_quran`, `quran_learning`,
`quran_classroom`, `quran_notification`, `quran_reporting`, or `quran_admin`). Use it for local
development only.

Portainer is included to view container logs and status in the browser:
`https://localhost:9443` (accept the self-signed certificate) or `http://localhost:9444`.
Create the local admin user on first visit. Portainer mounts the Docker socket, so use it for
local development only.

On first startup `quran-service` downloads the free KFGQPC Warsh v2.1 archive (about 9 MB) from
`https://cdn.quran.ws/KFGQPC/resources/quran-dev/uthmanic-warsh/UthmanicWarsh_v2-1.zip`
(or reuses the cached copy in `./data/quran-sources`), verifies its SHA-256, imports and
publishes the `kfgqpc-warsh-v2-1` edition. Set `APP_QURAN_AUTO_IMPORT_WARSH=false` to
disable this. The Mushaf reader also loads free Warsh SVG page artwork from the quran.ws
CDN (`APP_QURAN_WARSH_PAGE_ARTWORK_BASE_URL`; set empty to disable).

The same startup run reads the free EveryAyah.com Warsh listings and seeds per-ayah audio for
Abdul Basit (112 surahs whose numbering matches the Warsh Mushaf), Ibrahim Al-Dosary and
Yassin Al-Jazaery (Hafs-numbered folders mapped 1:1 through a bundled Warsh→Hafs ayah map:
6,019 ayahs across 113 surahs in contiguous runs; 195 split, merged, shifted or unnumbered
ayahs are reported as missing audio). Set
`APP_QURAN_AUTO_IMPORT_WARSH_AUDIO=false` to disable all audio seeding. This audio is for
non-commercial use only, with attribution and a link back to EveryAyah.com. See
[`docs/quran-source-assessment.md`](docs/quran-source-assessment.md) for the allow-list and
per-reciter configuration.

For local UI development with synthetic non-Quran data, set
`APP_QURAN_ALLOW_SYNTHETIC_PROVIDER=true` in `.env` (or environment). This seeds
`synthetic-test-v1` with 3 placeholder "ayahs" that are explicitly marked
synthetic/not Quran text.

To use MinIO instead of local storage, set `APP_STORAGE_TYPE=s3`,
`APP_STORAGE_ENDPOINT=http://localhost:9000`, `APP_STORAGE_ACCESS_KEY=minioadmin`,
`APP_STORAGE_SECRET_KEY=minioadmin` (the compose `minio-init` service creates the private
`quran-platform-private` bucket). For production, use real secrets from a secret manager and
a private S3 bucket with least-privilege credentials.

### Keycloak

`docker compose up -d keycloak` imports `infra/keycloak/realm-export.json`:

- Realm: `quran-platform` (issuer `http://localhost:8081/realms/quran-platform`)
- Public SPA client: `quran-platform-web` (legacy Authorization Code + PKCE `S256` client,
  redirect `http://localhost:4200/*`, adds audience `quran-platform-api` to access tokens)
- Confidential BFF client: `quran-platform-bff` (used by the backend to call Keycloak token
  and logout endpoints for login, register and refresh; secret in the dev realm export must be
  rotated)
- Bearer audience client: `quran-platform-api`
- Dev-only confidential service-account client: `quran-platform-admin` (used by registration
  and admin user management; enabled by default for local dev; rotate the secret)
- Realm role `PLATFORM_ADMIN` for platform administrators; group roles live in PostgreSQL.

Keycloak admin console: `http://localhost:8081` (bootstrap admin from `.env`). Users register
and sign in through the app's own login/register form. The backend calls Keycloak and stores
the tokens in HttpOnly cookies (`qp_access`, `qp_refresh`); the browser never talks to Keycloak
directly. You can also create a user in the admin console, then either grant the realm role
`PLATFORM_ADMIN` or let the API auto-provision the internal user on first request
(`APP_AUTO_PROVISION=true`; disable in production) and add group memberships through the API
as an admin.

The backend validates JWT signature, issuer, expiry and audience. Browser sessions use
HttpOnly cookies plus a double-submit CSRF cookie (`XSRF-TOKEN` / `X-XSRF-TOKEN`). Bearer
tokens are still accepted for API clients. Auth endpoints: `POST /api/v1/auth/login`,
`POST /api/v1/auth/register`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/session`.

## Frontend

The Angular 22 application lives in [`frontend/`](frontend/README.md). It is Arabic-first and
RTL-native, uses standalone components, signals/RxJS and lazy-loaded feature routes for student,
teacher, responsible, shared and admin areas plus the Warsh Mushaf reader, live classroom and
blackboard editor.

```bash
cd frontend
npm install
npm start                 # http://localhost:4200 (proxies /api to http://localhost:8080)
npm run build             # production bundle in frontend/dist/frontend
npm test -- --watch=false # Vitest unit tests
```

Authentication uses the backend BFF endpoints (`/api/v1/auth/*`): tokens stay in `HttpOnly`
cookies, state-changing requests use the `XSRF-TOKEN` / `X-XSRF-TOKEN` double-submit pattern,
and no tokens or client secrets are stored in the browser. In the separate frontend repository the
typed API layer is generated from its `docs/openapi.yaml` snapshot (synced from this repository)
via `scripts/generate-models.py`; components never call `HttpClient` directly. Errors are mapped from RFC 9457 Problem Details, including
`409 STALE_VERSION` conflict handling for blackboard and lesson-block autosave, `422` field
errors and `403` permission states. The frontend bundles no Quran text or audio: when no
edition is published it shows an explicit empty state, and synthetic fixtures are labelled as
non-Quran.

## Database and migrations

Each service owns its PostgreSQL schema and Liquibase changelog under
`<service>/src/main/resources/db/changelog/` (table ownership is listed in
[`docs/MIGRATION_NOTES.md`](docs/MIGRATION_NOTES.md)). `access-service` owns users, groups,
memberships and substitutes; `quran-service` owns editions, ayahs, pages, reading positions
and audio catalogs; `learning-service` owns courses, lessons, resources, blackboards,
Tajweed rules and corrections; `classroom-service` owns schedules, sessions, attendance,
follow-ups and verse activities; `notification-service` owns notifications, preferences and
delivery attempts. `reporting-service` and `admin-service` keep no domain tables and aggregate
through internal APIs. `audit_events` and `outbox_events` exist in every service database so
audit/outbox writes share the local business transaction. On startup Liquibase applies that
service's changesets and Hibernate only validates
(`spring.jpa.hibernate.ddl-auto=validate`).

Startup seeding is idempotent and isolated per step per owning service: `quran-service`
seeds `WARSH` riwaya metadata and optionally imports/publishes the free KFGQPC Warsh v2.1
edition and EveryAyah audio; `learning-service` seeds the 21 canonical Tajweed rules and 12
system course templates. The synthetic non-Quran provider remains opt-in.

See [`docs/MIGRATION_NOTES.md`](docs/MIGRATION_NOTES.md) for rollback and rules for future
migrations.

## Configuration

All configuration is environment-driven; see [`.env.example`](.env.example) and each
`<service>/src/main/resources/application.yml` (`platform-gateway/src/main/resources/application.yml`
for the gateway). Important values:

- Per-service database: `SPRING_DATASOURCE_URL` (defaults to each service's own local
  database; legacy `DATABASE_URL` is also accepted as a fallback), `SPRING_DATASOURCE_USERNAME`
  / `DATABASE_USER`, `SPRING_DATASOURCE_PASSWORD` / `DATABASE_PASSWORD`
- Internal service calls: `APP_INTERNAL_API_KEY` (shared `X-Internal-Api-Key` for
  `/internal/v1/**`), `APP_CLIENTS_ACCESS_URL`, `APP_CLIENTS_QURAN_URL`,
  `APP_CLIENTS_CLASSROOM_URL`, `APP_CLIENTS_LEARNING_URL`, `APP_CLIENTS_NOTIFICATION_URL`,
  `APP_CLIENTS_REPORTING_URL`, `APP_CLIENTS_ADMIN_URL`; `APP_EVENTS_RELAY_ENABLED`
  (notification-service always disables relay to itself)
- Gateway upstreams: `ACCESS_SERVICE_URL`, `QURAN_SERVICE_URL`, `CLASSROOM_SERVICE_URL`,
  `LEARNING_SERVICE_URL`, `NOTIFICATION_SERVICE_URL`, `REPORTING_SERVICE_URL`,
  `ADMIN_SERVICE_URL`; `SERVER_PORT` (gateway default `8080`, services `8101`–`8107`)
- `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_AUDIENCE`, `APP_CORS_ALLOWED_ORIGINS`
- `KEYCLOAK_BFF_CLIENT_ID`, `KEYCLOAK_BFF_CLIENT_SECRET`, `APP_AUTH_COOKIE_SECURE`
  (set `true` when served over HTTPS), `APP_KEYCLOAK_ADMIN_ENABLED`,
  `KEYCLOAK_ADMIN_CLIENT_SECRET`
- `APP_TOKEN_SECRET` (HMAC secret for local signed storage URLs — rotate outside dev)
- `APP_STORAGE_TYPE` (`local` or `s3`) and S3 settings
- `APP_JOBS_ENABLED` (disable scheduled workers in tests)
- `APP_EXPORT_PDF_FONT_PATH` (optional licensed Arabic Unicode font, e.g. Noto Naskh Arabic)
- `APP_QURAN_AUTO_IMPORT_WARSH` (default `true`), `APP_QURAN_WARSH_CACHE_DIR`,
  `APP_QURAN_WARSH_SOURCE_URL` (optional mirror override), `APP_QURAN_WARSH_PAGE_ARTWORK_BASE_URL`
- `APP_QURAN_AUTO_IMPORT_WARSH_AUDIO` (default `true`), `APP_QURAN_WARSH_AUDIO_BASE_URL`
  (Abdul Basit folder override); full reciter list under `app.quran.free-warsh-audio.reciters`
  in `quran-service/src/main/resources/application.yml`
- `APP_QURAN_ALLOW_SYNTHETIC_PROVIDER` (default `false`)
- Notification integration flags: `APP_EMAIL_ENABLED`, `APP_WHATSAPP_ENABLED`, etc.

Policy toggles under `app.policy.*` (in `application.yml`) cover attendance thresholds
(3 consecutive / 5 in 30 days, excused excluded), `PARTIAL` attendance disabled by default,
teacher membership management, responsible access to corrections/verse activities, student
audio submissions, and attendance image name display. Defaults are conservative and listed
in [`docs/OPEN_DECISIONS.md`](docs/OPEN_DECISIONS.md).

## API and documentation

- OpenAPI contract: [`docs/openapi.yaml`](docs/openapi.yaml), merged from each service's test-generated `/v3/api-docs.yaml` slice by `scripts/merge-openapi.py`. Each service exposes its own `/v3/api-docs`, `/v3/api-docs.yaml` and Swagger UI `/swagger-ui.html` on its port.
- Microservice boundaries, database ownership, internal APIs, outbox relay and gateway
  behavior: [`docs/MICROSERVICES.md`](docs/MICROSERVICES.md)
- Endpoint catalogue, authorization, errors, pagination, idempotency, audit/outbox semantics:
  [`docs/api.md`](docs/api.md)
- Warsh Quran source assessment and free KFGQPC usage rights:
  [`docs/quran-source-assessment.md`](docs/quran-source-assessment.md)
- Open product/implementation decisions and configurable boundaries:
  [`docs/OPEN_DECISIONS.md`](docs/OPEN_DECISIONS.md)
- Migration notes: [`docs/MIGRATION_NOTES.md`](docs/MIGRATION_NOTES.md)

The public API lives under `/api/v1` and is called through the gateway on port `8080`; the
gateway forwards each request to the owning service and rejects `/internal/**` with `403`.
Errors use RFC 9457 `application/problem+json` with stable `code` and `traceId`. Every
response includes `X-Trace-Id`; logs include `traceId` via MDC.

## Tests

```bash
mvn test                                  # all modules: unit + integration tests (embedded PostgreSQL)
mvn verify                                # full reactor build + tests
python3 scripts/merge-openapi.py          # regenerate docs/openapi.yaml from service slices
python3 scripts/merge-openapi.py --check  # verify docs/openapi.yaml is in sync (needs PyYAML)
```

If you run Maven as root inside a container, embedded PostgreSQL `initdb` fails. Run the
container with `-u $(id -u):$(id -g)`. For an offline build, pass `-o` and a populated
`-Dmaven.repo.local=...` repository.

Integration tests start an embedded PostgreSQL instance (`TestDatabase`), run the owning
service's Liquibase changelog, validate its JPA schema, and exercise local domain behavior
with cross-service internal clients mocked where needed. `platform-common` tests internal
client retries/timeouts/circuit breaker and remote user resolution; `platform-data` tests
admin aggregation fallback; `platform-gateway` tests routing, cookie forwarding, internal
path blocking and RFC 9457 edge errors. Coverage includes:

- per-service schema validation, Liquibase bootstrap, startup seeding
- scheduling recurrence across DST boundaries and session-generation idempotency
- session list time/status filter behaviour
- lesson block registry (20 types), invalid HTML/JS and copied Quran text rejection
- Quran synthetic provider read APIs, dataset import/publish gating
- resource upload intent → signed PUT → complete verification, disallowed content types,
  signature/active-markup rejection, cross-group download denial
- correction lifecycle and authorization (draft invisibility, publish outbox, student
  practice-only, resolve/reopen, responsible default privacy)
- group boundaries, expired substitute teacher rejection, ID-guessing bypass checks
- attendance thresholds (3 consecutive, excused excluded, rolling window logic), `PARTIAL`
  disabled, finalize immutability, follow-up transitions
- notification idempotency, preferences/consent validation, outbox retry/backoff, delivery
  attempt recording, relayed event handling
- JWT-missing/forged responses as RFC 9457, record-scoped access control via MockMvc
- per-service OpenAPI slice coverage: each service integration test's
  `exposesOwnOpenApiSliceForAggregatedContract` calls `/v3/api-docs.yaml`, writes
  `<service>/target/openapi.yaml`, asserts its public paths and `bearerAuth`, and confirms no
  `/internal/v1` paths; CI verifies merged `docs/openapi.yaml` is in sync

Tests disable the free Warsh startup import and use the synthetic provider only inside the test
profile; they never touch real Quran content or the network.

## Background jobs

All workers are idempotent and safe to retry (disable with `APP_JOBS_ENABLED=false`):

- outbox worker in each service (backoff, max 8 attempts); non-notification services relay
  supported domain events to notification-service `/internal/v1/events` at-least-once, which
  creates notifications idempotently; notification-service consumes its own reminder events
  locally and disables the relay for itself
- schedule → future session generation (classroom-service, horizon configurable, default 10
  weeks)
- session/assignment/verse-activity reminders (notification-service, deterministic idempotency
  keys, reading classroom/learning internal APIs)
- absence threshold detection (classroom-service, cron default 02:30)
- stale upload intent cleanup and stuck-scan rescan (learning-service)
- course export processing PDF/PPTX async (learning-service)
- blackboard preview/export rendering, also generated on demand (learning-service)

## Architecture overview

The backend is a Maven multi-module microservice reactor. Each deployable service is a
Spring Boot application with its own database, Liquibase changelog and REST controllers:

```
platform-common/   shared config, security (JWT + BFF cookies), storage, HTTP clients, errors
platform-data/     shared audit + transactional outbox entities/services
access-api/        DTOs + InternalClient contract for access-service
access-service/    auth, users, groups, memberships
quran-api/         DTOs + InternalClient contract for quran-service
quran-service/     Quran editions, Mushaf pages, audio metadata, reading positions
learning-api/      DTOs + InternalClient contract for learning-service
learning-service/  courses, lessons, assignments, corrections, resources, blackboard
classroom-api/     DTOs + InternalClient contract for classroom-service
classroom-service/ schedules, sessions, attendance, verse activities
notification-api/  DTOs + InternalClient contract for notification-service
notification-service/ notifications, preferences, delivery attempts, reminder workers
reporting-service/ self/teacher/responsible/admin/group reports
admin-service/     audit events and outbox operations
platform-gateway/  edge proxy for /api/v1/**, blocks /internal/**, CORS, X-Trace-Id
```

Inside each service the code is **package-by-feature** with layered subpackages:

```
<service>/src/main/java/com/example/quranplatform/
  <feature>/
    controller/  REST controllers (HTTP translation only)
    service/     service interfaces
      impl/      @Service implementations with transactional business logic
    mapper/      MapStruct mappers
    repository/  Spring Data JPA repositories
    entity/      JPA entities, enums and value types
    dto/         request/response records
  internal/controller/  /internal/v1/** endpoints for other services
```

The gateway forwards `/api/v1/**` to the owning service by path prefix and never exposes
`/internal/**`. Services call each other through `/internal/v1/**` with
`X-Internal-Api-Key: $APP_INTERNAL_API_KEY`. A service owns its data; there are no
cross-database joins. Domain events are written to the service-local `outbox_events` table
and relayed to notification-service over internal HTTP with at-least-once retries.

Dependency direction inside a module is strictly `controller → service interface → impl →
repository/entity`; controllers inject only service interfaces, never `*ServiceImpl` classes.
DTOs are standalone records with no dependency on entities. Simple entity → DTO mappings are
generated by MapStruct (`@Mapper(componentModel = "spring")`) with Lombok via
`lombok-mapstruct-binding`.

Every service enforces record-scoped authorization in its service layer; external IDs owned
by another service are resolved through internal APIs rather than cross-database joins.
Controllers only translate HTTP. Audit rows capture actor, action, target, safe before/after
and trace correlation. Domain events are written transactionally to the service-local
`outbox_events` table and relayed to notification-service for idempotent delivery.

## Security and privacy checklist implemented

- OAuth2 resource server validation (issuer/signature/expiry/audience), no local passwords.
- Server-side group/record-scoped authorization for every endpoint; admins audited.
- `/internal/v1/**` guarded by `X-Internal-Api-Key` (`APP_INTERNAL_API_KEY`) and blocked at the
  gateway; gateway forwards cookies/bearer auth and owns the single CORS response policy.
- Stateless API, CSRF double-submit for cookie sessions, bearer tokens exempt from CSRF.
- Private storage only; short-lived signed URLs generated through the API; no public
  private-file URLs. Signed download issuance is audited.
- Upload content-type allowlist + signature/markup inspection + size/SHA-256 verification;
  active markup/scripts rejected.
- Validation at API boundary + domain revalidation + database constraints.
- RFC 9457 errors without stack traces; correlated safe logs (no tokens/signed URLs/content).
- No public endpoints for student recordings or attendance images.

## Known limitations / production hardening

- Free Warsh audio is non-commercial only (EveryAyah.com has no formal site-wide licence;
  reciters hold rights). Abdul Basit has no seeded audio for surahs 26 and 67 because
  EveryAyah numbering differs from Warsh numbering. Ibrahim Al-Dosary and Yassin Al-Jazaery
  use Hafs-numbered folders mapped 1:1 through the bundled ayah map (quran-ws/quran-text,
  CC BY 4.0): 6,019 ayahs across 113 surahs are seeded, while 195 split, merged, shifted or
  unnumbered ayahs (including surah 103) intentionally have no audio and are returned as
  `missingAyahs` rather than approximated. The Warsh text and
  page artwork use the free KFGQPC digital Mushaf; operators should spot-check the text against
  an authorised printed Mushaf before production use.
- Email and WhatsApp notification adapters are logging/no-op boundaries until provider
  credentials/integrations are configured; WhatsApp without credentials fails retryably so
  the outbox preserves the event.
- Upload inspection is a local signature/markup check; integrate a malware/content-disarm
  scanner behind the same inspection boundary before production use.
- Keycloak Admin API integration is enabled by default for local dev (registration uses it).
  Configure least-privilege service credentials and rotate the dev secrets outside local dev.
- No data-retention/deletion job yet; legal/hosting retention decision is open.
- Google Meet URLs are stored/validated manually; no Calendar/Meet API provisioning.
- No realtime blackboard collaboration (single-teacher editing with optimistic locking).
- Integration tests use an embedded PostgreSQL helper (`TestDatabase`) rather than Docker
  Testcontainers so they run in environments without Docker.

## CI, Docker and VM deployment

- Backend workflow `.github/workflows/ci.yml`: on every push/PR it runs `mvn -B -ntp verify`,
  installs PyYAML and runs `python3 scripts/merge-openapi.py --check`, and uploads per-module
  surefire reports on failure. On `main` it builds one image per service and pushes them to GHCR.
  An optional SSH deploy job updates the backend stack when the repository variable
  `DEPLOY_ENABLED=true` is set; it is skipped by default because GitHub-hosted runners cannot
  reach a VirtualBox/NAT VM. The frontend is a separate Git repository (the `frontend/` directory
  is ignored by the backend `.gitignore`) with its own workflow, Dockerfile and nginx config.
- `Dockerfile`: multi-stage Maven/JRE build with `ARG SERVICE`; builds
  `mvn -pl ${SERVICE} -am ...` and runs the selected Spring Boot jar as a non-root user.
  `.dockerignore` keeps frontend, docs, local data and build output out of the build context.
- `docker-compose.yml`: local development stack with PostgreSQL and
  `infra/postgres/init-databases.sql` (one database per service), Keycloak (realm import),
  MinIO + bucket initialization, all seven services (`access-service` through `admin-service` on
  `8101`–`8107`), `platform-gateway` on `8080`, Adminer on `8082`, and Portainer. Containers
  reach Keycloak as `http://keycloak:8080`, each other through internal service URLs, and
  `quran-service`/`classroom-service`/`learning-service` keep per-service data volumes under `/data`.
- `docker-compose.prod.yml`: VM/production-style stack pulling the same services from GHCR,
  adding the nginx-served `frontend` service on `APP_PORT` (default 80) and exposing only
  loopback debug ports for Keycloak and the gateway. `deploy/.env.production.example` is the VM
  env template.
- Split-repository setup, VirtualBox/Ubuntu manual pull deployment, optional GitHub Actions SSH
  deployment (`DEPLOY_ENABLED`), Keycloak admin promotion and TLS/production notes are documented
  in [`deploy/README.md`](deploy/README.md).
