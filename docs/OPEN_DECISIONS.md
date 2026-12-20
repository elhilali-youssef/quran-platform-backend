# Open Decisions and Configurable Boundaries

The product specification lists decisions that require product-owner confirmation. None of
these have been invented as permanent policy. Each is represented by a configurable boundary
with a conservative default; update this document when a decision is confirmed.

## Product-spec open decisions

| # | Decision | Current implementation boundary / default | Status |
|---|---|---|---|
| 1 | Exact Warsh Mushaf edition, source dataset, page count and license | Resolved: KFGQPC permits free use of its digital Mus'haf al-Madinah in websites and software. Startup imports the free KFGQPC Uthmanic Warsh v2.1 JSON (6,214 ayahs, 604 pages, SHA-256 verified) from the quran.ws mirror as `kfgqpc-warsh-v2-1`; free Warsh SVG page artwork is served from the quran.ws CDN. See `docs/quran-source-assessment.md`. | **Resolved — free KFGQPC usage rights** |
| 2 | Approved reciters and audio distribution rights | Free EveryAyah.com Warsh recitations are auto-seeded for three reciters: Sheikh Abdul Basit (128 kbps, per-ayah files in Warsh numbering, 112 surahs; skips 26 and 67 due to ayah-numbering mismatch), Sheikh Ibrahim Al-Dosary (128 kbps) and Sheikh Yassin Al-Jazaery (64 kbps). The latter two folders use Hafs numbering and are mapped 1:1 through a bundled Warsh→Hafs ayah map derived from quran-ws/quran-text `data/ayah-map.json` (CC BY 4.0): 6,019 of 6,214 ayahs across 113 surahs are seeded as 208 contiguous playable runs, including surah 1 (ayahs 1–5); 195 split, merged, shifted or unnumbered ayahs (including surah 103) are left without audio and reported in `missingAyahs` on a `200` incomplete playback plan. EveryAyah publishes no site-wide licence; terms are **non-commercial** use, credit reciter and EveryAyah.com, link back, no alteration. Disable with `APP_QURAN_AUTO_IMPORT_WARSH_AUDIO=false` for commercial use or replace via the admin audio API. | **Resolved for non-commercial use; commercial use needs another source** |
| 3 | Arabic-only MVP or Arabic + French at launch | API returns Arabic content and stores `preferred_language`; error messages are English technical text, domain labels have Arabic/English pairs. No locale negotiation implemented yet. | Open |
| 4 | Google Meet: one link per group or one link per session | Meet URL stored per session (`Session.meetUrl`) with optional schedule default (`GroupSchedule.meetUrl`); no Google API calls. Per session is authoritative. | Open (per-session default) |
| 5 | Session creation calls Google Calendar/Meet APIs or stores URLs | URLs are stored/validated only via `MeetingProvider` boundary (manual URL provider); no calendar integration. | Open (manual URLs) |
| 6 | Attendance thresholds and late/partial policy | Configurable via `app.policy.*` / properties: 3 consecutive absences, 5 in a rolling 30-day window, excused excluded (`count-excused-absences=false`), `PARTIAL` disabled, `LATE` allowed. Defaults in `application.yml`. | Open (configurable defaults) |
| 7 | Student audio submissions in MVP | Feature flag `app.policy.student-audio-submissions-enabled=true` (configurable); assignment submissions accept text/audio references subject to flag checks. | Open (enabled via flag) |
| 8 | Minors participation and guardian workflow | Not modeled. `RESPONSIBLE` is a group-scoped role for coordination/follow-up, not a legal guardian consent workflow. | **Awaiting legal/product confirmation** |
| 9 | Whether responsibles can edit memberships or only attendance/follow-up | Policy flags: `teacher-can-manage-memberships=false`, `teacher-can-mark-attendance=true`, `responsible-can-view-corrections=false`, `responsible-can-review-verse-activity=false`. Membership changes require explicit permission/admin. | Open (least-privilege defaults) |
| 10 | Courses group-specific or shared across groups | Both: `GROUP` scope (single group) and `SHARED_CATALOG` scope (published catalog assigned to groups with availability windows). | Resolved technically; defaults support both |
| 11 | Blackboard single-teacher editing or simultaneous collaboration | Single-teacher editing with optimistic `expectedVersion` concurrency (`409 STALE_VERSION`), immutable version history, restore-as-new-version and PNG export. No realtime collaboration. | Confirmed single-teacher per spec |
| 12 | Notification channels and WhatsApp Business availability | In-app notifications always stored. External channels require per-user preference `enabled && consentGiven`. Email/WhatsApp adapters are no-op/logging unless configured; WhatsApp fails retryably if enabled without provider credentials. | Open (channel availability) |
| 13 | Hosting region, data retention and legal/privacy requirements | No destructive retention job implemented; audit/outbox rows retained indefinitely. Configure external retention only after legal confirmation. | **Awaiting legal/hosting decision** |
| 14 | Branding, product name and final design tokens | Backend-neutral; OpenAPI title is generic (`Quran & Tajweed Learning Platform API`); license placeholder `Proprietary - project license TBD`. | Open |

## Backend implementation assumptions (documented, changeable)

- **Keycloak** owns all authentication. The Angular app uses a backend-for-frontend flow:
  it calls `/api/v1/auth/login`, `/register`, `/logout`, and `/session`; the backend calls
  Keycloak with the confidential `quran-platform-bff` client and keeps tokens in HttpOnly
  cookies (`qp_access`, `qp_refresh`). A double-submit `XSRF-TOKEN` / `X-XSRF-TOKEN` cookie
  protects state-changing browser requests. The backend is also an OAuth2 resource server
  validating issuer, signature, expiry and `aud` (`KEYCLOAK_AUDIENCE`, default
  `quran-platform-api`) for bearer clients. `realm_access.roles` and client roles are mapped
  to `ROLE_*` authorities; only `ROLE_PLATFORM_ADMIN` has global meaning. Group roles live in
  PostgreSQL.
- **Auto-provisioning**: a valid JWT subject not yet present in `app_user` is provisioned
  on first authenticated request when `app.security.auto-provision=true`; disable in
  environments requiring explicit admin invitation.
- **Free Quran data**: the KFGQPC Uthmanic Warsh v2.1 dataset is auto-imported and published at
  startup when `app.quran.auto-import-free-warsh=true` (default). The archive is verified against
  its official SHA-256 and cached locally. Free Warsh SVG page artwork is linked from the quran.ws
  CDN for the `kfgqpc-warsh-v2-1` edition when `app.quran.free-warsh.page-artwork-base-url` is set.
  Free Warsh audio from EveryAyah.com (configured list: Abdul Basit, Ibrahim Al-Dosary, Yassin
  Al-Jazaery; per-ayah MP3) is auto-seeded when `app.quran.auto-import-free-warsh-audio=true`
  (default) with reciter-specific attribution and a link to EveryAyah.com; it is non-commercial.
  Abdul Basit skips surahs 26 and 67 because their EveryAyah file numbering differs from Warsh
  ayah numbering. Ibrahim Al-Dosary and Yassin Al-Jazaery use Hafs-numbered folders and map
  Warsh ayahs 1:1 through the bundled ayah map derived from quran-ws/quran-text
  `data/ayah-map.json` (CC BY 4.0), seeding 6,019 ayahs across 113 surahs in contiguous runs;
  the 195 split, merged, shifted or unnumbered ayahs are skipped rather than approximated and
  appear in `missingAyahs` on an incomplete `200` playback plan. Audio playback speed/repeat
  controls are client-side only.
- **Synthetic data** is never presented as Quran content: it is namespaced
  `synthetic-test-v1`, marked `synthetic=true`, has non-Quranic text and synthetic license
  metadata, and is disabled unless `app.quran.allow-synthetic-provider=true`.
- **Storage**: local signed-URL storage is the default for development; S3-compatible
  private storage is configured with `APP_STORAGE_TYPE=s3`. No private object is served
  from a public bucket URL; downloads are short-lived signed URLs.
- **Exports**: course exports are asynchronous jobs (`PDF`/`PPTX`), attendance exports are
  generated through the attendance export endpoint, and blackboard PNG previews are stored
  via object storage. PDF Arabic rendering uses a configured/licensed Unicode font
  (`app.export.pdf-font-path`) with system Noto/DejaVu fallback.
- **File inspection**: local uploads are validated by magic-byte signature, size, SHA-256
  checksum and active-markup checks (`ResourceFileInspector`). This is a development
  boundary; production should place a malware/content-disarm scanner behind the same
  inspection step.
- **Attendance images** allow showing absent student names by default
  (`attendance-image-allow-absent-names=true`) because this is an internal group follow-up
  tool; set to `false` if the product owner requires redaction.
- **Outbox**: all event-driven notifications/reminders go through `outbox_events` with
  unique idempotency keys; retries back off and stop at 8 attempts (`FAILED`), with an
  admin-only retry endpoint. External provider failures are retryable while in-app
  notification rows remain deduplicated.
- **Course versioning**: published versions are immutable; editing requires a draft version
  clone; publishing validates all blocks and publishes atomically.

## Microservices architecture decisions (v0.2.0)

The backend was refactored from a single Spring Boot monolith into seven services plus an edge
gateway (15 Maven modules). Full module/service boundaries, database ownership, internal HTTP
communication, circuit-breaker behavior, outbox relay and gateway semantics are documented in
[`MICROSERVICES.md`](MICROSERVICES.md). Summary of decisions:

- **Boundaries**: `access`, `quran`, `learning`, `classroom`, `notification`, `reporting` and
  `admin` services; shared `platform-common`, `platform-data` and `platform-gateway`; each
  service owns its PostgreSQL database, Liquibase changelog and entities. No cross-service
  repository/entity access; reads/writes use authenticated internal HTTP APIs
  (`X-Internal-Api-Key`).
- **Gateway**: `platform-gateway` (port 8080) is a stateless servlet proxy with a static route
  table. It forwards `/api/v1/**` preserving cookies, headers, body, query and trace ids, owns
  CORS and always blocks `/internal/**` with `403 FORBIDDEN`. Each service still enforces JWT
  and group/record authorization itself.
- **Failure handling**: `InternalClient` uses timeouts, one retry for transient failures, no
  retry for 4xx, and an in-process per-URL circuit breaker; no Spring Cloud/Feign/Resilience4j
  is used because those artifacts are unavailable in the offline build.
- **Events**: domain events are written transactionally to the local outbox; non-notification
  services relay them to notification-service (`POST /internal/v1/events`) at-least-once.
  notification-service disables the relay and consumes its own reminder events locally.
- **Aggregation**: reporting-service and admin-service own no domain data; they aggregate
  through internal clients and `AdminInternalClient` (including partial-outage tolerance and
  retry fallback by event id across service databases).
- **OpenAPI**: each service exposes its own `/v3/api-docs.yaml` slice; service integration tests
  write `target/openapi.yaml`, and `scripts/merge-openapi.py` merges them into the published
  combined contract `docs/openapi.yaml`.
- **Docker Compose**: runs all services on their documented ports plus gateway 8080; fresh
  PostgreSQL volumes initialize the seven service databases through
  `infra/postgres/init-databases.sql`. Local storage volumes are per service.
