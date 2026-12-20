# Quran & Tajweed Learning Platform — Functionalities & Project Delivery Summary

**Version:** `0.2.0-SNAPSHOT`  
**Backend:** Java 21, Spring Boot 3.3.5, Maven multi-module microservices reactor  
**Frontend:** Angular 22 single-page application  
**Database:** PostgreSQL 16, one database per service, Liquibase migrations  
**Status:** Microservices refactor completed; full backend reactor tests, frontend tests/build, merged OpenAPI check, Docker Compose validation, and live gateway smoke checks pass.

This document is a complete overview of what the platform does and what was implemented or changed in this project. More detailed references are linked at the end.

---

## 1. Executive Summary

The project is a Quran and Tajweed learning platform covering:

- Keycloak-backed authentication with a backend-for-frontend cookie session and CSRF protection.
- Group management with group-scoped roles (`STUDENT`, `TEACHER`, `RESPONSIBLE`), substitutes, and platform admins.
- Arabic-first Warsh Mushaf reader with the free KFGQPC Warsh v2.1 dataset, page artwork, ayah regions, reading positions, and free EveryAyah Warsh audio for three reciters (Abdul Basit, Ibrahim Al-Dosary, Yassin Al-Jazaery).
- Scheduling and session management with DST-safe recurring lessons, session workspace, change history, summaries, and lifecycle transitions.
- Attendance, finalization, exports, absence thresholds, and follow-up workflows.
- Courses, templates, versioning, modules, lessons, a 20-type block registry, quizzes, progress, notes, bookmarks, PDF/PPTX exports, and analytics.
- Interactive blackboard with versioning, optimistic concurrency, restore, and PNG export.
- Tajweed taxonomy and recitation correction lifecycle.
- Assignments, submissions, audio-submission policy, and verse activities.
- Private resource storage with short-lived signed upload/download URLs and file inspection.
- Notifications, preferences, idempotent outbox events, reminder jobs, reporting, audit logs, and admin outbox operations.
- Angular 22 frontend for students, teachers, responsible coordinators, and platform admins with Arabic/English i18n and RTL support.
- A microservices architecture of **15 Maven modules**, seven deployable domain services, and a stateless edge gateway, fully containerized with Docker Compose and checked in CI.

---

## 2. Technology Stack

### Backend

- Java 21, Spring Boot 3.3.5, Maven reactor.
- Spring Web MVC, Spring Data JPA (`ddl-auto=validate`), Bean Validation.
- PostgreSQL 16 with Liquibase changelogs owned per service.
- Spring Security OAuth2 Resource Server with Keycloak JWT validation.
- Backend-for-frontend login/register/logout/session flow with HttpOnly cookies.
- RFC 9457 Problem Details with stable error codes and `traceId`.
- MapStruct + Lombok for DTO mapping.
- springdoc OpenAPI 3 per-service slices and merged contract.
- JDK `java.net.http.HttpClient` for internal service calls and gateway proxying.
- S3-compatible object storage (AWS SDK v2) plus local filesystem signed-URL storage adapter.
- OpenPDF and Apache POI for PDF/PPTX exports; Java2D for blackboard rendering.
- JUnit 5, MockMvc, and embedded PostgreSQL integration tests.

### Frontend

- Angular 22 standalone components, signals, RxJS, lazy-loaded routes.
- TypeScript strict mode, SCSS design tokens, RTL/LTR layouts.
- Typed API services and generated OpenAPI models.
- Vitest + jsdom unit tests.
- Arabic-first UI with English translations via `translations.ts`.

### Infrastructure

- Docker multi-stage builds with per-service `ARG SERVICE`.
- Docker Compose: PostgreSQL, Keycloak, MinIO, seven domain services, gateway, Adminer, Portainer.
- GitHub Actions CI: Maven verify, OpenAPI merge check, test report artifacts.

---

## 3. Repository Architecture

### 3.1 Maven Modules

| Module | Port | Database | Responsibility |
|---|---:|---|---|
| `platform-common` | - | - | Shared config, security, HTTP clients, storage, errors, OpenAPI utilities, remote current-user resolution |
| `platform-data` | - | shared per-service tables | Audit and outbox entities/services, notification relay, admin aggregation client |
| `access-api` | - | - | DTOs and internal client contract for access-service |
| `access-service` | 8101 | `quran_access` | BFF authentication, users, groups, memberships, substitutes |
| `quran-api` | - | - | DTOs and internal client contract for quran-service |
| `quran-service` | 8102 | `quran_quran` | Editions, surahs, ayahs, pages, reading positions, reciters, audio, dataset import/publish |
| `learning-api` | - | - | DTOs and internal client contract for learning-service |
| `learning-service` | 8104 | `quran_learning` | Courses, lessons, resources, blackboards, Tajweed rules, corrections, assignments |
| `classroom-api` | - | - | DTOs and internal client contract for classroom-service |
| `classroom-service` | 8103 | `quran_classroom` | Schedules, sessions, attendance, absence follow-ups, verse activities |
| `notification-api` | - | - | DTOs and internal client contract for notification-service |
| `notification-service` | 8105 | `quran_notification` | Notifications, preferences, delivery attempts, event consumption, reminders |
| `reporting-service` | 8106 | `quran_reporting` | Aggregated student/teacher/responsible/group/admin reports |
| `admin-service` | 8107 | `quran_admin` | Audit/outbox aggregation, listing, summary, retry |
| `platform-gateway` | 8080 | - | Public `/api/v1/**` edge proxy, CORS, trace IDs, `/internal/**` blocking |

### 3.2 Shared and Service Boundaries

- Each service has its own Spring Boot application, database, Liquibase changelog, entities, repositories, services, and controllers.
- No service accesses another service's database tables or repositories directly.
- Cross-service data is read/written through authenticated internal HTTP APIs under `/internal/v1/**`.
- Each `*-api` module contains only shared DTO/internal records and client interfaces required by other services.
- `platform-data` puts `audit_events` and `outbox_events` in every service database so local business writes, audits, and outbox rows share one transaction.
- Services use package-by-feature structure: `controller`, `service`, `service/impl`, `mapper`, `repository`, `entity`, `dto`, with `internal/controller` for internal APIs.
- Dependency direction inside a service is `controller → service interface → implementation → repository/entity`.

---

## 4. Functional Scope

### 4.1 Authentication, Session, and Users

- **Keycloak ownership:** no local passwords; users are mapped by immutable Keycloak `sub`.
- **BFF auth endpoints:**
  - `POST /api/v1/auth/login`
  - `POST /api/v1/auth/register`
  - `POST /api/v1/auth/logout`
  - `GET /api/v1/auth/session`
- **Session cookies:** `qp_access` and `qp_refresh` are HttpOnly, SameSite=Lax, path `/api`; rotation/refresh supported.
- **CSRF:** double-submit cookie `XSRF-TOKEN` / header `X-XSRF-TOKEN` for cookie-authenticated state changes; bearer API clients are exempt.
- **JWT validation:** issuer, signature, expiry, and audience (`KEYCLOAK_AUDIENCE`).
- **Roles:** global `PLATFORM_ADMIN`; group roles `STUDENT`, `TEACHER`, `RESPONSIBLE` with validity dates and active/ended statuses.
- **Auto-provisioning:** valid JWT subject can be provisioned into `app_user` when enabled.
- **Profile:** `GET/PATCH /api/v1/users/me` updates name, phone, preferred language, timezone.
- **Admin users:** list/invite, activate/disable, grant/revoke platform admin through Keycloak Admin API boundary; audited.
- **Current-user resolution:** access-service resolves users locally; other services call access-service `POST /internal/v1/users/resolve`.

### 4.2 Groups, Memberships, and Substitutes

- Paginated group listing with status filters; admins see all groups, other users see groups they belong to.
- Group creation (admin), detail read, metadata update, archive/reactivate.
- Membership add/update/end/transfer for students, teachers, and responsibles.
- Partial unique index prevents duplicate active student membership per user/group.
- Member candidates lookup and group role information returned in DTOs.
- Substitute teacher assignments with validity windows; expired substitutes grant no access.
- Server-side group/record-scoped authorization on every endpoint.
- Audited actions and outbox events for membership/role changes.
- Group visibility and teaching permission checks are exposed to other services through access internal APIs.

### 4.3 Quran Reader and Warsh Content

- **No Quranic text is committed to the repository.**
- **Free KFGQPC Uthmanic Warsh v2.1 import at startup:**
  - Downloads or reuses cached archive from quran.ws mirror.
  - Verifies official archive SHA-256.
  - Extracts `UthmanicWarsh_v2-1 data/warshData_v2-1.json`.
  - Validates 114 surahs, 6,214 ayahs, 604 pages, contiguous numbering, non-empty text.
  - Publishes edition code `kfgqpc-warsh-v2-1` with checksum, license, attribution, validation report.
  - Isolated seeding steps so one failure does not stop startup; idempotent by edition code.
- **Reader APIs:**
  - Published editions and edition detail.
  - Surah list and ayahs by surah.
  - Ayah detail by stable UUID.
  - Mushaf page with ayah regions and normalized 15-line coordinate metadata.
  - Resolve canonical `(surah, ayah)` references.
  - Paginated text search without text normalization/generation.
  - Per-user reading positions per edition.
- **Page artwork:** free Warsh SVG pages from quran.ws CDN; frontend Mushaf viewer renders artwork and highlights ayah regions.
- **Manual admin import/publish:** multipart import, dataset version listing/detail, validation reports, explicit publish.
- **Synthetic test provider:** clearly marked `synthetic-test-v1`; disabled by default and never presented as Quran.
- **Warsh font fix:** frontend bundles `UthmanicWarsh_v2-1/font/uthmanic_warsh_v21.ttf` at `frontend/public/fonts/uthmanic_warsh_v21.ttf`; `styles.scss`, `mushaf-viewer.ts`, and `docs/quran-source-assessment.md` align to avoid incorrect ayah marks.

### 4.4 Quran Audio

- Quran reciter listing compatible with an edition/riwayah.
- Playback plan endpoint returns verified segments, offsets, URLs, missing ayahs, and next segment.
- **Free EveryAyah Warsh audio seeding (configurable reciter list):**
  - `abdul-basit-warsh` (128 kbps, Warsh-numbered folder): one verified asset per eligible surah; seeds 112 surahs and skips 26 and 67 because EveryAyah numbering differs from Warsh.
  - `ibrahim-al-dosary-warsh` (128 kbps) and `yassin-al-jazaery-warsh` (64 kbps): their EveryAyah folders use Hafs numbering, so each Warsh ayah is mapped 1:1 through the bundled Warsh→Hafs map derived from quran-ws/quran-text `data/ayah-map.json` (CC BY 4.0). Seeding creates one verified asset per contiguous playable run (208 runs, 6,019 ayahs across 113 surahs, including surah 1 ayahs 1–5); 195 split, merged, shifted or unnumbered ayahs (including all of surah 103) are skipped rather than approximated and appear in `missingAyahs`.
  - Playback plans are returned as `200` with `complete=false` and `missingAyahs` when no verified segments exist for a range (instead of `404`), and the UI shows a localized unavailable-audio hint.
  - Reciter-specific non-commercial attribution, byte-size/bitrate-estimated durations.
  - Idempotent per reciter and mapped run/surah; already covered ranges are skipped without duplicating assets, fully covered reciters skip the directory download, and a failure for one reciter does not block the others.
- Admin reciter create/activate, audio attribution create/list/verify, audio asset create/list/verify.
- Playback speed/repeat controls are client-side only; recordings are not modified or re-hosted.
- Non-commercial terms require crediting the reciter and EveryAyah.com and linking back.

### 4.5 Scheduling and Sessions

- Weekly group schedules with day/time/timezone/effective dates/optional meeting URL.
- DST-safe recurrence calculation.
- Future session generation from schedules, idempotent and horizon-configurable (default 10 weeks).
- Session listing with optional `from`, `to`, and `status` filters.
- Create one-off session with validation (start < end, timezone, Meet URL).
- Session lifecycle: publish, start/live, cancel with reason, complete.
- Change history for edits; Meet URL change events.
- Session Quran references and post-session summaries (save/publish).
- Purpose-built **session workspace read model** combining session/group, viewer permissions, Meet URL, Quran references, readable resources, visible blackboards, and summaries of attendance, corrections, assignments, and verse activities.
- Record-scoped authorization and audit/outbox side effects.

### 4.6 Attendance and Absence Follow-Up

- Attendance statuses: `PRESENT`, `LATE`, `ABSENT`, `EXCUSED`; `PARTIAL` disabled by default via policy.
- Bulk mark attendance and single-record patch.
- Only active group students accepted; IDs verified server-side.
- Finalize attendance requires complete records; finalized attendance becomes immutable.
- Group attendance overview with date filters.
- Attendance export jobs plus short-lived signed download URLs.
- Policy control for showing absent student names in attendance images.
- Absence thresholds configurable: 3 consecutive absences or 5 in a rolling 30-day window; excused excluded by default.
- Follow-up lifecycle `OPEN → ACKNOWLEDGED → RESOLVED/DISMISSED`; idempotent scan endpoint and scheduled scan.
- Audited markings/finalization/exports/follow-ups and outbox follow-up events.

### 4.7 Verse Activities

- Student submits an optional verse reflection once per session/student.
- Student can edit before deadline/presentation under rules.
- Teacher/responsible visibility controlled by policy.
- Teacher review with feedback and mark-presented action.
- Activity type, definitions, and sections metadata supported.
- Audited actions and deadline reminder events.

### 4.8 Courses, Lessons, and Quizzes

- System and custom course templates; 12 system templates seeded.
- Group-scoped courses and shared catalog assignments with availability windows.
- Course creation, detail, metadata updates, duplication, versioning.
- Published versions are immutable; edits require draft versions; explicit publish with validation.
- Modules and lessons CRUD on draft versions.
- **20 lesson block types:** `TEXT`, `QURAN_AYAH`, `TAJWEED_RULE`, `IMAGE`, `DIAGRAM`, `YOUTUBE_VIDEO`, `EXTERNAL_VIDEO`, `AUDIO`, `BLACKBOARD_REFERENCE`, `CALLOUT`, `TABS`, `ACCORDION`, `STEPPER`, `FLASHCARD`, `QUIZ`, `REFLECTION`, `ASSIGNMENT`, `FILE_ATTACHMENT`, `RELATED_LESSON`, `SLIDE_BREAK`.
- Block validation rejects active HTML/scripts/unsafe URLs and copied Quran text; Quran content must reference edition/ayah IDs.
- Max 200 blocks per lesson; at most one quiz block per lesson.
- Student progress, private notes, and private bookmarks.
- Quiz definitions/attempts/objective grading/teacher review.
- Course exports: asynchronous PDF/PPTX jobs with optional idempotency key, polling, signed download URLs, Arabic Unicode font support/fallback.
- Course analytics for teachers/admins/responsible users.
- Audit and outbox events for course creation/publishing/export etc.

### 4.9 Tajweed Rules and Recitation Corrections

- Authenticated Tajweed taxonomy endpoint; 21 canonical rules seeded by learning-service.
- Admin create/update Tajweed rules.
- Correction lifecycle:
  - `DRAFT` on creation by session teacher.
  - Publish → `OPEN` with outbox event.
  - Student practice → `PRACTICED`.
  - Resolve/reopen by teacher.
- Draft corrections invisible to students; status history tracked.
- Students only see their own published corrections; teachers/responsibles are record-scoped.
- Responsible access to corrections is policy-controlled.
- Integrated with ayah edition references and Tajweed rule validation.

### 4.10 Assignments and Submissions

- Create assignments on sessions with optional due date.
- Teacher/student visibility rules; student assignment list.
- Student submissions with attempt history; latest remains current.
- Audio submission references are policy-flagged and validated for ownership/readability.
- Teacher review/feedback/grade.
- Audited actions and assignment created/due reminder events.

### 4.11 Resources and Private Storage

- Upload flow: create upload intent → signed upload URL → direct PUT → complete/verify → scan → available.
- Allowed content types include PDF, common images, audio formats, MP4/WebM video, plain text, PPTX, DOCX; HTML/active markup rejected.
- Validation checks object existence, declared size, SHA-256 checksum, magic-byte signature, and active markup.
- Local storage mode uses HMAC-signed short-lived `/api/v1/storage/local/upload|download` URLs.
- S3-compatible private storage mode returns presigned URLs and uses a private bucket.
- Resource metadata retrieval and short-lived signed download links only; download-link issuance audited.
- Stale upload cleanup and stuck-scan worker.
- Background storage is per service instance; Compose mounts separate data volumes for quran/classroom/learning services.

### 4.12 Interactive Blackboard

- Single-teacher editing per session board.
- Board pages with validated document schema (`schemaVersion: 1`): `STROKE`, `TEXT`, `LINE`, `RECT`, hex colors, arrows, references.
- Optimistic concurrency with `expectedVersion`; mismatch returns `409 STALE_VERSION`.
- Immutable version history and restore-as-new-version.
- PNG preview/export via private object storage and short-lived signed URL.
- Visibility rules and `canEdit` permissions.
- Frontend editor supports pen/highlighter/eraser/line/arrow/rect/text, undo/redo, zoom, paged boards, debounced autosave, conflict reload, version restore, PNG export, linked ayah references, read-only mode.

### 4.13 Notifications and Delivery

- Paginated caller notification inbox and unread count.
- Mark one or all notifications read; record-scoped.
- Per-user notification type/channel preferences with consent validation.
- In-app notifications always stored; email/WhatsApp adapters are optional and no-op/logging until configured.
- Delivery attempts recorded as `SENT`/`FAILED`/`SKIPPED`.
- Domain events written to service-local outbox and relayed to notification-service at-least-once; creation deduplicated by event key + recipient.
- Retry/backoff up to 8 attempts; failed events inspectable/retriable by admin.
- Reminder worker for sessions, assignments, and verse activity deadlines with deterministic idempotency keys.

### 4.14 Reporting

- Caller learner progress report.
- Teacher report scoped to assigned groups.
- Responsible coordination report respecting privacy policies.
- Group report over date range.
- Platform admin report.
- reporting-service owns no domain tables; aggregates through internal service APIs and tolerates partial service failures where implemented.

### 4.15 Administration, Audit, and Outbox

- Admin user directory, invite, status change, platform-admin role grant/revoke.
- Admin Quran dataset import/list/detail/publish.
- Admin reciter/attribution/audio asset management.
- Admin Tajweed rule management (served from learning-service).
- Audit log listing with filters (actor, action, target, date range, pagination).
- Outbox event listing/filtering, status summary, and retry of only `FAILED` events.
- Admin aggregation uses `AdminInternalClient` with per-service audit/outbox internal endpoints, partial outage tolerance, and retry fallback by event ID across service databases.
- Every admin mutation audited.

### 4.16 Frontend Functionalities

- **Roles/areas:** student, teacher, responsible, platform admin, shared pages, forbidden page.
- **Routes:**
  - Auth: `/auth/login`
  - Student: `/student/home`, `/student/sessions`, `/student/sessions/:sessionId`, `/student/learning`, `/student/corrections`, `/student/assignments`, `/student/progress`
  - Teacher: `/teacher/overview`, `/teacher/groups`, `/teacher/groups/:groupId`, `/teacher/sessions`, `/teacher/sessions/:sessionId`, `/teacher/sessions/:sessionId/classroom`, `/teacher/courses`, `/teacher/courses/:courseId`, `/teacher/students/:studentId`
  - Course templates: `/courses/templates`
  - Responsible: `/responsible/overview`, `/responsible/groups`, `/responsible/attendance`, `/responsible/sessions/:sessionId/attendance`, `/responsible/follow-up`, `/responsible/reports`
  - Mushaf reader: `/quran`, `/quran/:editionId/page/:pageNumber`, `/quran/:editionId/surah/:surahNumber/ayah/:ayahNumber`
  - Blackboard: `/blackboards/:boardId`
  - Shared: `/notifications`, `/profile`, `/forbidden`
  - Admin: `/admin/overview`, `/admin/users`, `/admin/quran`, `/admin/outbox`
- **Auth UX:** BFF login/register/logout/session; no browser tokens/secrets; route guards; 401 session recovery; CSRF header configuration.
- **State:** `ContextService` exposes user, groups, active group, roles, permissions, default route; group selection persisted.
- **Typed API layer:** `core/api/*.api.ts` plus generated `models.ts`; components do not call `HttpClient` directly.
- **Error handling:** RFC 9457 Problem Details mapped to localized UI; handles `FORBIDDEN`, `GROUP_ACCESS_DENIED`, `STALE_VERSION`, `INVALID_STATE`, validation errors, `DEPENDENCY_UNAVAILABLE`, etc.
- **i18n/RTL:** Arabic default, English toggle, `[Arabic, English]` translation tuples, persisted locale, RTL/LTR direction switching.
- **Design system:** icons, badges, empty/error states, avatar, page header, confirm dialogs, toasts, search input.
- **Shared components:** audio dock, attendance status control, autosave indicator, correction composer, file uploader, resource preview, lesson block view, Quran reference picker, page tabs.
- **Warsh Mushaf reader:** published editions only, explicit empty state, synthetic labels, page artwork/ayah regions, reading position, audio dock with playback plan/missing ayahs/attribution, bundled Warsh font.
- **Live classroom:** Mushaf panel, blackboard panel, session summary/notes, roster/attendance snapshot, recitation queue from verse activities/corrections, quick correction composer, meeting link, context sidebar.
- **Courses:** teacher course list, template gallery, 3-pane builder, 20 block types, quiz builder, versions/publish, assignments, export polling/download, analytics; student learning with progress/notes/bookmarks/quizzes.
- **Attendance/follow-up:** statuses, unmarked distinction, finalization gating/read-only finalized view, PNG export/download/native sharing, absence follow-up scan and updates.
- **Notifications/reports/admin:** inbox/unread/preferences, role reports, admin user/role management, Quran administration, outbox/audit views.
- **No mock Quran content:** frontend bundles no Quran text, fake images, or audio; data comes from API; synthetic data is labelled.
- **Frontend tests:** i18n helpers, formatters, RFC 9457 mapping, API query/URL helpers, route guards, status mapping, attendance counters, audio range validation, lesson block validation, Quran reference/region helpers, autosave indicator, Mushaf viewer.

---

## 5. Architecture and Cross-Cutting Behavior

### 5.1 Gateway (`platform-gateway`)

- Stateless Spring MVC servlet proxy on port `8080`, using JDK `java.net.http.HttpClient` and a static route table.
- Routes `/api/v1/**` to the owning service by path, including special prefixes for grouped resources (`/groups/{id}/courses`, `/sessions/{id}/assignments|blackboards|corrections`, etc.).
- Forwards method, path, query, body, `Authorization`, cookies, CSRF headers, trace IDs, content headers, and selected conditional headers.
- Preserves multiple upstream `Set-Cookie` headers.
- Blocks `/internal/**` with `403 FORBIDDEN` without calling upstream.
- Owns CORS response policy, strips upstream `access-control-*` headers, handles preflight OPTIONS through Spring Security.
- Maps unknown route → `404 ROUTE_NOT_FOUND`; unavailable upstream → `502 DEPENDENCY_UNAVAILABLE`; timeout → `504 DEPENDENCY_UNAVAILABLE`.
- Adds/propagates `X-Trace-Id` and RFC 9457 error body with `traceId`.

### 5.2 Internal Communication

- Shared `InternalClient` over JDK HTTP client:
  - Configurable connect/read timeouts.
  - One retry for 5xx/transport failures.
  - No retry for 4xx.
  - Downstream Problem Details translated into `ApiException`.
  - Per-base-URL in-process circuit breaker; open circuit fails fast with `503 DEPENDENCY_UNAVAILABLE`.
- `InternalApiKeyFilter` protects `/internal/v1/**` with `X-Internal-Api-Key` (`APP_INTERNAL_API_KEY`).
- No Spring Cloud, Eureka, Feign, WebFlux, Kafka, RabbitMQ, or Resilience4j; discovery is environment-driven base URLs.

### 5.3 Database Ownership and Migrations

- Seven PostgreSQL databases:
  - `quran_access`
  - `quran_quran`
  - `quran_learning`
  - `quran_classroom`
  - `quran_notification`
  - `quran_reporting`
  - `quran_admin`
- Each service owns its Liquibase changelog under `<service>/src/main/resources/db/changelog/`.
- Every service has `001-init-schema` for its owned tables (plus `audit_events` and `outbox_events`).
- `classroom-service` additionally has `002-verse-activity-details.sql`.
- Original monolith constraints/indexes (including `uq_group_membership_active_student`) were preserved inside the owning service.
- No cross-service foreign keys; identifiers for other services' aggregates are indexed UUID columns validated through internal APIs.
- Bootstrap rollback intentionally drops/recreates the service schema; future migrations must be additive, backward-compatible, and have non-destructive rollback.
- `infra/postgres/init-databases.sql` creates all seven databases for fresh Docker volumes.

### 5.4 Seeding

- **quran-service (`QuranStartupSeeder`):**
  - `WARSH` riwaya metadata.
  - Free KFGQPC Warsh v2.1 edition import/publish.
  - Free EveryAyah Warsh audio seeding for Abdul Basit, Ibrahim Al-Dosary and Yassin Al-Jazaery (mapped 55-surah subset for the Hafs-numbered folders).
  - Optional `synthetic-test-v1` edition when explicitly enabled.
- **learning-service (`LearningStartupSeeder`):**
  - 21 canonical Tajweed rules, version `1.0`.
  - 12 system course templates.
- Seed data is not baked into migrations; all seeders are idempotent per owning service.

### 5.5 Events, Outbox, and Background Jobs

- Domain writes append to local `outbox_events` in the same transaction.
- Every service's `OutboxWorker` processes pending events with exponential backoff and max 8 attempts → `FAILED`.
- Non-notification services relay supported events via `NotificationEventRelay` to `POST /internal/v1/events` on notification-service.
- Notification-service disables relay-to-self and consumes its own reminder events locally.
- Domain event types include session created/changed/postponed/cancelled/published, meet-link changed, session reminder, course material published, correction published, assignment created/due reminder, session summary published, absence follow-up created, verse activity deadline, membership changed, role changed.
- Supported jobs:
  - Outbox dispatch/relay.
  - Schedule → future session generation (classroom-service).
  - Session/assignment/verse-activity reminders (notification-service).
  - Absence threshold scan (classroom-service, cron default 02:30).
  - Stale upload intent cleanup and stuck-scan rescan (learning-service).
  - Course PDF/PPTX export processing (learning-service).
  - Blackboard preview/export rendering (learning-service).
- All jobs are idempotent and can be disabled with `APP_JOBS_ENABLED=false`.

### 5.6 Security and Privacy Controls

- OAuth2 JWT issuer/signature/expiry/audience validation; no local passwords.
- BFF cookie session with HttpOnly cookies; double-submit CSRF protection; bearer tokens accepted for API clients.
- Server-side group/record authorization for all endpoints; admins audited.
- Internal APIs protected by shared key and blocked at gateway.
- Private storage only; short-lived signed URLs; signed download issuance audited.
- Upload allowlist, magic-byte signature/markup inspection, size/checksum verification, active markup rejection.
- Validation at API boundary, domain revalidation, database constraints.
- RFC 9457 errors without stack traces; trace correlation through `X-Trace-Id`/MDC; sensitive tokens/URLs/file contents not logged.
- No public endpoints for student recordings or attendance images.
- Gateway blocks `/internal/**`; service CORS still exists for direct port access; gateway presents one browser CORS policy.

### 5.7 API Conventions

- Public base path `/api/v1` through gateway on `8080`.
- Idempotency:
  - Upload intents and signed verification.
  - Course export idempotency key.
  - Outbox/notification deduplication.
  - Schedule session generation keys.
  - Absence follow-up uniqueness.
  - Optimistic concurrency (`expectedVersion` / `If-Match`) with `409 STALE_VERSION`.
  - Explicit state transitions with `409 INVALID_STATE`.
- Pagination: `PageResponse<T>` with `content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`.
- Stable error codes: `VALIDATION_FAILED`, `UNAUTHORIZED`, `FORBIDDEN`, `GROUP_ACCESS_DENIED`, `NOT_FOUND`, `ROUTE_NOT_FOUND`, `CONFLICT`, `INVALID_STATE`, `STALE_VERSION`, `UNSUPPORTED_MEDIA_TYPE`, `FEATURE_DISABLED`, `DEPENDENCY_UNAVAILABLE`, `INTERNAL_ERROR`.
- Health: `/actuator/health` on gateway and each service.
- OpenAPI: each service exposes `/v3/api-docs`, `/v3/api-docs.yaml`, `/swagger-ui.html` on its own port; merged contract is `docs/openapi.yaml`.

### 5.8 Configuration

Environment driven via `.env.example` and per-service `application.yml`:

- Database: `SPRING_DATASOURCE_URL` (legacy fallback `DATABASE_URL`), username/password settings.
- Internal calls: `APP_INTERNAL_API_KEY`, `APP_CLIENTS_<SERVICE>_URL`, `APP_EVENTS_RELAY_ENABLED`.
- Gateway upstreams: `ACCESS_SERVICE_URL`, `QURAN_SERVICE_URL`, `CLASSROOM_SERVICE_URL`, `LEARNING_SERVICE_URL`, `NOTIFICATION_SERVICE_URL`, `REPORTING_SERVICE_URL`, `ADMIN_SERVICE_URL`; `SERVER_PORT`.
- Keycloak/OAuth: issuer, audience, BFF client credentials, admin client settings, cookie secure flag.
- CORS: `APP_CORS_ALLOWED_ORIGINS`.
- Storage: type local/s3, local path, bucket/region/endpoint/keys, token secret.
- Jobs/exports: jobs flag, optional PDF Arabic font path.
- Notifications: email/WhatsApp feature flags and provider settings.
- Quran: KFGQPC Warsh import/cache/mirror/artwork URL, EveryAyah audio import and reciter list/folder/bitrate/attribution config, synthetic provider flag.
- Policy: attendance thresholds, excused exclusion, partial attendance, teacher membership management, responsible privacy flags, student audio submissions, attendance image name display.

---

## 6. Testing, Verification, and Quality

### 6.1 Backend Tests

Full reactor test suite result: **BUILD SUCCESS — 25 test classes, 72 tests, 0 failures, 0 errors, 0 skipped.**

| Module | Test classes | Tests |
|---|---:|---:|
| `platform-common` | 2 | 6 |
| `platform-data` | 1 | 4 |
| `access-service` | 2 | 8 |
| `quran-service` | 6 | 13 |
| `learning-service` | 3 | 8 |
| `classroom-service` | 4 | 12 |
| `notification-service` | 2 | 6 |
| `reporting-service` | 2 | 6 |
| `admin-service` | 2 | 4 |
| `platform-gateway` | 1 | 5 |
| **Total** | **25** | **72** |

Coverage areas include:

- Internal client retries/timeouts/circuit breaker and remote user resolution.
- Admin aggregation fallback.
- Gateway forwarding (method/path/query/body/cookies/auth/CSRF/trace/multiple Set-Cookie), route table coverage, `/internal/**` blocking, RFC 9457 edge errors, upstream failure.
- Per-service schema validation, Liquibase bootstrap, startup seeding, OpenAPI slice generation.
- Access authentication/session/authorization, group/membership/substitute rules, mapper tests.
- Quran synthetic provider read APIs and dataset import/publish gating, multi-reciter EveryAyah configuration binding, Warsh→Hafs 1:1 mapping coverage (6,019 ayahs / 208 runs / 113 surahs), run-based seeding/idempotency, and incomplete playback plans returning `200` with `missingAyahs` instead of `404`.
- Learning lesson block validation, resources upload/download/signature/markup checks, corrections lifecycle, assignments, blackboard, Tajweed rules.
- Classroom scheduling DST recurrence, session generation idempotency, session list time/status filters, attendance thresholds/finalization/follow-ups, verse activities, context smoke/mapper.
- Notification idempotency, preferences/consent, outbox retry/backoff, delivery attempts, relayed events.
- Reporting aggregation and admin audit/outbox retry/fallback.
- JWT missing/forged RFC 9457 responses and record-scoped access control via MockMvc.
- Each service integration test writes `<service>/target/openapi.yaml` and asserts owned public paths, `bearerAuth`, and no `/internal/v1` paths.

Tests use embedded PostgreSQL and synthetic fixtures only; free Warsh imports are disabled in tests and no test touches real Quran content or the network.

### 6.2 Frontend Tests and Build

- `npm test -- --watch=false`: **12 test files, 29 tests passed**.
- `npm run build`: **succeeded** (existing stylesheet budget warnings for `mushaf-viewer.ts` and `app-shell.scss`).
- `generate-models.py --check`: generated models remain in sync with `docs/openapi.yaml` (193 schemas).

### 6.3 Contract, Compose, and Live Smoke Checks

- `python3 scripts/merge-openapi.py --check`: **docs/openapi.yaml is up to date**.
- Merged contract: **141 paths, 193 schemas**, `bearerAuth`, gateway server URL.
- `docker compose config -q`: **passed** for both `docker-compose.yml` and `docker-compose.prod.yml`.
- YAML validation passed for `.github/workflows/ci.yml`, `frontend/.github/workflows/ci.yml`, `docker-compose.yml`, `docker-compose.prod.yml`, and `docs/openapi.yaml`.
- Nginx config syntax checked and built SPA bundle served with `/healthz`, deep-link fallback, and `/api` proxy to the gateway verified in a temporary container.
- Live admin report through the gateway verified with a temporary platform-admin token: `integrations` is an object and `quran.recentDatasets` is an array of typed dataset objects (no JSON-stringified fields); temporary user/app row removed afterwards.
- Live local gateway checks passed:
  - `/actuator/health` returns `200`.
  - `/api/v1/auth/session` returns `authenticated=false` and forwards `XSRF-TOKEN` `Set-Cookie` through gateway.
  - CORS preflight for `http://localhost:4200` returns allowed methods/headers/credentials.
  - Unknown route returns RFC 9457 `404 ROUTE_NOT_FOUND` with `traceId`.
  - Authenticated routes through gateway return RFC 9457 `401 UNAUTHORIZED` when anonymous.
  - Live Warsh audio seeding for Yassin Al-Jazaery and Ibrahim Al-Dosary created 153 new run assets each (208 assets / 6,019 segments per reciter; 112 / 208 / 208 total assets for Abdul Basit, Ibrahim, Yassin), and a second startup skipped all downloads (idempotent).
  - Live playback plans through gateway: surah 1 ayah 5 for Yassin returns `200 complete=true` with Hafs file `001006.mp3`; surah 1 ayahs 6–7 return `200 complete=false missingAyahs=[6,7] segments=[]`; surah 2 ayahs 197–201 return `200` with playable segments and `missingAyahs=[199]` (no raw `404`).

---

## 7. DevOps, CI, and Operations

### 7.1 Dockerfile

- Multi-stage Maven build (`maven:3.9.9-eclipse-temurin-21`) and JRE 21 runtime.
- `ARG SERVICE` selects the service module; builds `mvn -pl "${SERVICE}" -am package` and copies the selected jar to `/app/app.jar`.
- Non-root `app` runtime user.
- Creates `/data/local-storage` and `/data/quran-sources`; runtime env defaults point service storage/cache there.
- `.dockerignore` excludes frontend, docs, scripts, infra, local data, targets, IDE files, and attachments.

### 7.2 Docker Compose

Services:

- `postgres` with `infra/postgres/init-databases.sql` and persistent volume.
- `keycloak` with realm import.
- `minio` and `minio-init` for S3-compatible development storage.
- `access-service` (8101), `quran-service` (8102), `classroom-service` (8103), `learning-service` (8104), `notification-service` (8105), `reporting-service` (8106), `admin-service` (8107).
- `platform-gateway` (8080).
- `adminer` database UI (8082).
- `portainer` container UI (9443/9444) for local development.
- Per-service data volumes for quran datasets/cache, classroom exports, and learning storage.
- Internal service URLs and `APP_INTERNAL_API_KEY` wired via environment.
- `notification-service` relay disabled for itself.

> Fresh DB init runs only on a new `postgres-data` volume. Existing volumes require manual database creation or `docker compose down -v`.

### 7.3 CI/CD and VM Deployment

- Backend `.github/workflows/ci.yml`:
  - `test`: Java 21 Temurin + Maven `mvn -B -ntp verify`; Python 3.12 + PyYAML for `python3 scripts/merge-openapi.py --check`; uploads `*/target/surefire-reports/` artifacts on failure.
  - `images`: matrix build of all eight backend images via `Dockerfile` (`SERVICE` build arg) and push to GHCR as `<repo>-<service>:sha-<commit>` and `:latest` (main only).
  - `deploy` (main only, gated by repository variable `DEPLOY_ENABLED=true`; skipped by default): syncs `docker-compose.prod.yml`, `infra/` and `deploy/.env.production.example` to the VM over SSH, pulls backend/infrastructure images and runs `docker compose -f docker-compose.prod.yml up -d` for them.
- Frontend `.github/workflows/ci.yml` (in the separate frontend repository): `npm ci`, `python3 scripts/generate-models.py --check`, unit tests and build; pushes the nginx-based frontend image to GHCR; deploy job is similarly gated by `DEPLOY_ENABLED=true` and updates only the `frontend` service.
- VirtualBox/NAT deployment (default mode): GitHub-hosted runners cannot reach a VM behind NAT, so deploy jobs are skipped and images are pulled manually on the Ubuntu VM via `docker compose -f docker-compose.prod.yml pull && up -d`; images are accessed through public GHCR packages or a `read:packages` PAT.
- `frontend/Dockerfile` + `frontend/nginx.conf`: Node 24 production build served by nginx; SPA history fallback; `/api/` proxied to `platform-gateway:8080` with Docker DNS re-resolution; `/healthz`.
- `frontend/docs/openapi.yaml`: contract snapshot used by the frontend model generator in its own repository.
- `docker-compose.prod.yml` + `deploy/.env.production.example`: GHCR image stack with persistent `keycloak-data` volume, loopback-only Keycloak/gateway debug ports, public `APP_PORT` frontend, and required-secret validation.
- `deploy/README.md`: split-repository layout, VirtualBox/NAT manual pull deployment runbook, optional GitHub Actions secrets/variables (`DEPLOY_ENABLED`), first admin promotion, rollback and TLS/production notes.

### 7.4 Scripts

- `scripts/merge-openapi.py`: merges per-service `target/openapi.yaml` slices into `docs/openapi.yaml`; `--check` verifies sync.
- `frontend/scripts/generate-models.py`: regenerates typed frontend models from the frontend `docs/openapi.yaml` snapshot; `--check` verifies sync.

---

## 8. Documentation Delivered

| File | Contents |
|---|---|
| `README.md` | Full setup, microservices overview, frontend, DB, config, API, tests, jobs, security, limitations, CI/Docker |
| `docs/api.md` | Edge semantics, auth, RFC 9457, traces, pagination, idempotency, audit/outbox, full endpoint catalogue |
| `docs/openapi.yaml` | Merged OpenAPI 3 contract (141 paths, 190 schemas) |
| `docs/MICROSERVICES.md` | Module graph, DB ownership, internal communication, gateway, events, storage boundaries, trade-offs |
| `docs/MIGRATION_NOTES.md` | Per-service table ownership, changesets, rollback rules, seed data, migration conventions |
| `docs/OPEN_DECISIONS.md` | Product open decisions, policy defaults, implementation assumptions, microservice decisions |
| `docs/quran-source-assessment.md` | KFGQPC Warsh licensing/source/checksum, EveryAyah audio terms, import/seeding details, operator verification checklist |
| `frontend/README.md` | Frontend stack, commands, BFF auth, routes, architecture, feature notes, data policy, tests |
| `.env.example` | Complete local development configuration template |
| `PROJECT_SUMMARY.md` | This document |

---

## 9. Work Performed in the Microservices Transformation

The backend was refactored from a single Spring Boot monolith into a 15-module Maven reactor without changing the public frontend-facing `/api/v1/**` contract.

### Completed workstreams

1. **Repository split and module graph**
   - Created `platform-common`, `platform-data`, five `*-api` contract modules, seven deployable service modules, and `platform-gateway`.
   - Preserved package-by-feature structure, MapStruct mappers, validation, error conventions, and existing DTO contracts.
   - Kept Maven dependency graph acyclic; cyclic runtime needs use internal HTTP clients.

2. **Service extraction and data ownership**
   - Split monolith domains into access, quran, learning, classroom, notification, reporting, and admin services.
   - Created per-service Spring Boot applications, application classes, application.yml files, and Liquibase changelogs.
   - Split database schema by table ownership into seven PostgreSQL databases.
   - Replicated shared `audit_events` and `outbox_events` infrastructure tables in each service DB.
   - Added per-service `support/TestDatabase` and `ContextSmokeTest`.

3. **Internal APIs and clients**
   - Added `/internal/v1/**` endpoints on owning services for cross-service reads/writes.
   - Created `*-api` internal DTOs and `InternalClient`-based clients.
   - Protected internal endpoints with `InternalApiKeyFilter` and `X-Internal-Api-Key`.
   - Implemented `RemoteCurrentUserServiceImpl` resolving JWT subject through access-service.
   - Added `InternalClient` timeouts, single retry, Problem Details translation, and per-URL circuit breaker.

4. **Gateway**
   - Built stateless servlet `platform-gateway` on `8080` with static `GatewayRouteResolver`.
   - Added proxy forwarding preserving auth/cookies/CSRF/query/body/trace and multiple `Set-Cookie`.
   - Added `/internal/**` blocking filter, trace filter, CORS policy, and RFC 9457 error handling for unknown routes/unavailable/timed-out upstreams.

5. **Outbox relay and notification event consumption**
   - Added `NotificationEventRelay` in `platform-data`.
   - Non-notification services relay domain events to notification-service `/internal/v1/events`.
   - Notification-service consumes relayed events and local reminder events idempotently with relay-to-self disabled.
   - Implemented `AdminInternalClient` aggregation with partial-outage tolerance and event retry fallback.
   - Implemented reporting-service using internal clients only.

6. **OpenAPI and contract tooling**
   - Added `exposesOwnOpenApiSliceForAggregatedContract` to every service integration test; each writes `target/openapi.yaml`, asserts owned paths/bearer auth, and excludes `/internal/v1`.
   - Marked internal controllers `@Hidden`.
   - Added `scripts/merge-openapi.py` and regenerated `docs/openapi.yaml` (141 paths/190 schemas).
   - Verified frontend generated models remain unchanged.

7. **Frontend compatibility**
   - Updated `frontend/proxy.conf.json` to proxy only `/api` to gateway `http://localhost:8080`.
   - Updated `frontend/README.md` for gateway routing and per-service OpenAPI locations.
   - Verified no frontend source changes were required for the microservices split; all API paths route correctly through gateway except one pre-existing admin reciters gap noted below.
   - Kept Warsh font fix intact.

8. **Docker, Compose, and environment**
   - Reworked Dockerfile to build any service with `ARG SERVICE` and run as non-root.
   - Rewrote `docker-compose.yml` for seven services, gateway, Postgres per-service DB init, Keycloak, MinIO, Adminer, Portainer, and per-service volumes.
   - Updated `.env.example` with internal API key, service URLs, relay flag, DB/port guidance.
   - Updated `.dockerignore`.
   - Added legacy `DATABASE_URL` fallback to per-service `SPRING_DATASOURCE_URL`.

9. **CI and documentation**
   - Updated CI to run reactor verify plus OpenAPI merge check with Python/PyYAML.
   - Updated `README.md`, `docs/api.md`, `docs/MIGRATION_NOTES.md`, `docs/OPEN_DECISIONS.md`, `docs/quran-source-assessment.md`, and added `docs/MICROSERVICES.md`.
   - Added classroom HTTP test for session list `from`/`to`/`status` filters.
   - Verified all tests, builds, contract sync, Compose config, and live gateway behavior.

10. **Earlier platform functionality work reflected in the current codebase**
    - Implemented the full domain model, APIs, authorization, audit/outbox, scheduled jobs, tests, and OpenAPI contract.
    - Implemented Angular 22 application and Warsh Mushaf reader/font integration.
    - Imported/validated free KFGQPC Warsh text and EveryAyah audio on startup with licensing/attribution handling.
    - Implemented file upload security inspection, signed storage URLs, PDF/PPTX/PNG export paths, and policy-configurable attendance/notification behaviors.

---

## 10. Known Limitations, Open Decisions, and Identified Gap

### Content/licensing

- Quran text/artwork: free KFGQPC usage terms; operators should spot-check against an authorized printed Warsh Mushaf before production.
- EveryAyah Warsh audio: non-commercial use only, attribution and link back required; disable/replace for commercial use.
- Abdul Basit surahs 26 and 67 intentionally have no seeded audio due to EveryAyah/Warsh ayah-numbering mismatch.
- Ibrahim Al-Dosary and Yassin Al-Jazaery have seeded audio for 6,019 ayahs across 113 surahs through the 1:1 Warsh→Hafs map; the remaining 195 split, merged, shifted or unnumbered ayahs (including surah 103) intentionally have no seeded audio and are returned as `missingAyahs` until a split/merge-capable mapping layer or Warsh-numbered source is added.
- Synthetic provider is test-only and explicitly marked non-Quran.

### Product/implementation boundaries

- No email/WhatsApp provider implementation by default; adapters are no-op/logging and WhatsApp fails retryably when enabled without credentials.
- Upload inspection is local signature/markup validation; integrate antivirus/content-disarm scanning before production.
- No data-retention/deletion job yet; legal/privacy retention decision remains open.
- Google Meet URLs are manual/validated only; no Calendar/Meet API integration.
- No realtime multi-user blackboard collaboration; single-teacher editing with optimistic locking.
- Minors/guardian legal workflow not modeled; `RESPONSIBLE` is group-scoped coordination role.
- Locale negotiation not fully implemented; Arabic content plus stored preference and bilingual UI labels.
- Keycloak dev secrets/client settings must be rotated for non-local environments.
- Microservices use eventual consistency via outbox relay; no distributed transaction.
- Internal API key is shared secret; production should use secret manager/network policies.
- Circuit breaker is in-process/per-instance.
- Gateway is static forwarding proxy, not service discovery/load balancer.
- Integration tests use embedded PostgreSQL helper, not Docker Testcontainers.

### Known pre-existing frontend/backend mismatch

- `frontend/src/app/core/api/admin.api.ts` calls `GET /api/v1/admin/quran/reciters`, but `quran-service` currently exposes only `POST /api/v1/admin/quran/reciters` and `GET /api/v1/quran/reciters?editionId=` (active/compatible reciters). The admin Reciters tab cannot list inactive reciters until an admin GET endpoint is added or the frontend call is changed. This gap existed in the original monolith and is not caused by the microservices refactor.

---

## 11. Verification Commands

```bash
# Backend reactor tests
mvn test

# Full backend verification
mvn verify

# Regenerate / check merged OpenAPI contract (requires PyYAML)
python3 scripts/merge-openapi.py
python3 scripts/merge-openapi.py --check

# Docker Compose validation
docker compose config -q

# Frontend tests and production build
cd frontend
npm test -- --watch=false
npm run build

# Regenerate / check frontend models from docs/openapi.yaml
cd frontend
python3 scripts/generate-models.py
python3 scripts/generate-models.py --check
```

For offline Maven environments, use `-o` with a populated `-Dmaven.repo.local=...` repository. When running Maven inside a container, use `-u $(id -u):$(id -g)` so embedded PostgreSQL `initdb` works, and provide enough memory for the JVM test forks. On this working machine the IntelliJ-bundled Maven (`/snap/intellij-idea/172/plugins/maven-plugin/lib/maven3/bin/mvn`) with `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64` runs the offline build much faster than Docker Desktop.

---

## 12. Recent Updates — Admin Overview Fix and Deployment Pipeline

- Admin overview fix: `AdminReportDto` now references strongly typed `AdminIntegrationsDto`, `AdminQuranDto` and `AdminDatasetSummaryDto`; regenerated `reporting-service/target/openapi.yaml` and `docs/openapi.yaml` (193 schemas); `frontend/src/app/core/api/models.ts` regenerated; admin overview renders typed dataset summaries (`versionLabel`, `status`, `totalAyahs`, `synthetic`, `publishedAt`) instead of stringified JSON. Reporting integration test (5 tests) passes, reporting-service live image rebuilt and restarted, and live gateway `/api/v1/reports/admin` verified.
- Repository split prep: backend `.gitignore` excludes `frontend/`; frontend has its own `.github/workflows/ci.yml`, `Dockerfile`, `nginx.conf`, `.dockerignore`, `docs/openapi.yaml` snapshot and `--check`-capable `scripts/generate-models.py`; `.claude/` ignored.
- Deployment assets: `docker-compose.prod.yml`, `deploy/.env.production.example`, `deploy/README.md`; SSH deploy jobs gated by repository variable `DEPLOY_ENABLED=true` (skipped by default for VirtualBox/NAT VMs, which deploy by manual pull inside the VM).
- Verified locally: frontend build + 29 unit tests, reporting integration tests, OpenAPI/model sync checks, dev/prod compose config, both workflow YAML parses, nginx syntax + static/deep-link/proxy smoke tests. Both repositories were pushed to GitHub and image builds run in Actions; deployment target is an Ubuntu 26 VirtualBox VM using manual pull deployment.
