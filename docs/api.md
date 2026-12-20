# API Documentation

Base path: `/api/v1` (including the backend-for-frontend authentication routes under `/api/v1/auth/*`).

The generated, machine-readable contract is [`docs/openapi.yaml`](openapi.yaml) (OpenAPI 3.0.1).
It is the merged contract of seven independently deployed services, built by
`scripts/merge-openapi.py` from each service's test-generated `target/openapi.yaml` (each service
exposes its own `/v3/api-docs`, `/v3/api-docs.yaml` and Swagger UI `/swagger-ui.html` on its
port: access `8101`, quran `8102`, classroom `8103`, learning `8104`, notification `8105`,
reporting `8106`, admin `8107`). The OpenAPI document contains every request/response DTO,
field constraint, enum and path parameter. This page documents cross-cutting semantics and the
endpoint catalogue with authorization, idempotency and side effects.

## Microservices edge and routing

- Browser and API clients call the **gateway on port 8080** under `/api/v1/**` (and
  `/api/v1/auth/*`). The gateway forwards each path to the owning service using a static route
  table, preserving cookies, `Authorization`, CSRF headers, trace ids, query strings and body.
  Service-owned paths are still enforced by each service's own JWT/cookie security and group
  authorization.
- `/internal/**` endpoints are service-to-service only: the gateway rejects them at the edge
  with `403 FORBIDDEN`, and each service's `InternalApiKeyFilter` requires the shared
  `X-Internal-Api-Key` header. They are excluded from the public OpenAPI document.
- Gateway-level errors also use RFC 9457 Problem Details: unknown route `404 ROUTE_NOT_FOUND`,
  unavailable upstream `502 DEPENDENCY_UNAVAILABLE`, upstream timeout `504 DEPENDENCY_UNAVAILABLE`.
- Cross-service authorization/provisioning: access-service owns identity (`/api/v1/auth/*`,
  `/api/v1/users/me`, groups and memberships). Other services resolve the current JWT subject
  through access-service's internal resolve endpoint; reporting-service and admin-service
  aggregate data by calling internal APIs on the owning services.

## Authentication and authorization

- Authentication is delegated to **Keycloak**, but the browser talks only to this API
  (backend-for-frontend). `POST /api/v1/auth/login` and `POST /api/v1/auth/register` call
  Keycloak with the confidential `quran-platform-bff` client and set HttpOnly cookies
  (`qp_access`, `qp_refresh`). `POST /api/v1/auth/logout` revokes the session and clears the
  cookies. `GET /api/v1/auth/session` returns the current session or `{"authenticated":false}`.
  The backend never stores passwords.
- The backend validates JWT signature, issuer, expiry and audience (`aud` must contain
  `KEYCLOAK_AUDIENCE`, default `quran-platform-api`). The JWT `sub` maps to the immutable
  internal user ID (`app_user.keycloak_subject`). Missing/invalid tokens return
  `401 UNAUTHORIZED`.
- Browser requests authenticate with the `qp_access` cookie; the backend refreshes it with
  the `qp_refresh` cookie when it expires. State-changing browser requests must send the
  `X-XSRF-TOKEN` header equal to the `XSRF-TOKEN` cookie (double-submit CSRF protection).
  API clients can still send `Authorization: Bearer <access-token>`; bearer requests do not
  need a CSRF token.
- **Platform admin** is the only global role: realm/client role `PLATFORM_ADMIN`
  (`ROLE_PLATFORM_ADMIN`). All other roles are group-scoped rows in `group_memberships`
  (`STUDENT`, `TEACHER`, `RESPONSIBLE`) with `valid_from`/`valid_until` and `status`, plus
  `substitute_teacher_assignments` for temporary teachers. Expired or inactive memberships and
  substitutes never grant access.
- Authorization is enforced server-side per record/group; client-supplied `groupId`,
  `studentId`, or `ownerId` is verified against the caller's access. A `403` uses
  `GROUP_ACCESS_DENIED` for group-scoped denials and `FORBIDDEN` for role/admin denials.
- Elevated admin actions are audited.
- CORS allowlist comes from `APP_CORS_ALLOWED_ORIGINS` (default `http://localhost:4200`)
  with credentials enabled for cookie sessions. Set `APP_AUTH_COOKIE_SECURE=true` when the
  app is served over HTTPS.

## Errors — RFC 9457 Problem Details

All errors return `application/problem+json` with no stack traces:

```json
{
  "type": "https://api.quran-platform.example/problems/group-access-denied",
  "title": "Forbidden",
  "status": 403,
  "detail": "You do not have access to this group.",
  "instance": "/api/v1/groups/00000000-0000-0000-0000-000000000000",
  "code": "GROUP_ACCESS_DENIED",
  "traceId": "8c0f...",
  "errors": { "field": "message (validation failures only)" }
}
```

Stable `code` values (`ErrorCodes`):

| HTTP | `code` | Meaning |
|---|---|---|
| 400/422 | `VALIDATION_FAILED` | DTO/field validation, business validation, malformed input, unsupported attendance status |
| 401 | `UNAUTHORIZED` | Missing or invalid bearer token |
| 403 | `FORBIDDEN` | Role/platform-admin requirement not met |
| 403 | `GROUP_ACCESS_DENIED` | Caller lacks group/session/student-scoped access |
| 404 | `NOT_FOUND` | Resource does not exist or is not visible |
| 404 | `ROUTE_NOT_FOUND` | Gateway: no service route matches the path (gateway-generated) |
| 409 | `CONFLICT` | Uniqueness conflict (edition code, active duplicate membership, etc.) |
| 409 | `INVALID_STATE` | State transition or precondition not allowed (e.g. finalize already finalized attendance, edit published course version) |
| 409 | `STALE_VERSION` | Optimistic-lock/version mismatch (blackboard, lesson blocks, concurrent edits) |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Disallowed upload content type |
| 422/400 | `FEATURE_DISABLED` | Feature flag/policy disabled (e.g. PARTIAL attendance, synthetic provider, audio submissions) |
| 503/502/504 | `DEPENDENCY_UNAVAILABLE` | Keycloak admin API, cross-service internal call failure/circuit open, gateway upstream unavailable (502) or timeout (504) |
| 500 | `INTERNAL_ERROR` | Unexpected server error (details not leaked) |

Validation: Jakarta Bean Validation runs on request DTOs at the API boundary; services
revalidate critical invariants and database constraints back them up. Validation failures
include a field map in `errors`.

## Correlation and logging

Every response carries `X-Trace-Id` (caller may supply `X-Trace-Id`; otherwise generated).
The same id is placed in MDC as `traceId`, appears in `ProblemDetail.traceId`, and is
included in log lines via the `%X{traceId}` pattern. Tokens, signed URLs, passwords and
sensitive file content are never logged.

## Pagination, sorting, filtering

List endpoints that can grow unbounded return `PageResponse<T>`:

```json
{ "content": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0, "first": true, "last": true }
```

Query parameters: `page` (0-based), `size` (bounded), and endpoint-specific `sort`
(e.g. `name`, `scheduledStartAt`). Endpoint-specific filters (status, from/to, etc.) are in
the OpenAPI document. Small bounded lists (sessions of a day, lesson blocks, corrections of a
session, notifications preferences) return JSON arrays.

## Idempotency

- **Resource uploads**: two-step intent → signed `PUT` → `complete`. Completing verifies
  size, SHA-256 checksum and content signature; stale intents expire via worker.
- **Course exports**: optional `idempotencyKey` in the request body; repeated requests by the
  same user with the same key return the same export job.
- **Outbox/notifications**: every domain event is recorded with a unique idempotency key;
  per-user notification rows are deduplicated by `eventKey:userId`. Reminder jobs use
  deterministic keys (session + recipient + reminder window). Retries never duplicate
  user-visible notifications.
- **Session generation**: generated occurrences use a unique generation key; re-running
  generation never overwrites or duplicates existing sessions.
- **Absence detection**: follow-ups are unique per student/trigger/window and repeat scans
  are idempotent.
- **Optimistic concurrency**: blackboard page save requires `expectedVersion` equal to the
  page's current version number, otherwise `409 STALE_VERSION`. Lesson block replacement and
  other editable resources accept `expectedVersion` in the body or `If-Match` header and
  return `409 STALE_VERSION` on mismatch.
- **State transitions** (session lifecycle, corrections, assignments, verse activity,
  attendance finalization) reject invalid transitions with `409 INVALID_STATE`; repeating a
  finalization is rejected rather than silently accepted.

## Audit and outbox side effects

- **Audit** (`audit_events`): actor user id + Keycloak subject, action, target type/id,
  timestamp, request trace id, safe before/after summaries and optional reason. Actions
  include group/membership/substitute changes, role changes, session create/change/cancel/
  publish/complete/summary, attendance mark/update/finalize/export and follow-ups, correction
  create/update/publish/practice/resolve/reopen, course create/update/publish/export, resource
  upload intent/scan/download-link issuance, blackboard save/restore/export, Quran
  dataset import/publish, quiz/assignment/verse-activity actions, notification preference
  changes and admin retries.
- **Outbox** (`outbox_events` exists in every service database, written in the same local DB
  transaction as the business change): non-notification services relay supported events
  at-least-once to notification-service (`POST /internal/v1/events`), which creates
  notifications idempotently per event key + recipient and disables the relay for itself.
  Domain event types include `SESSION_CREATED`, `SESSION_CHANGED`, `SESSION_POSTPONED`,
  `SESSION_CANCELLED`, `SESSION_PUBLISHED`, `MEET_LINK_CHANGED`, `SESSION_REMINDER`,
  `COURSE_MATERIAL_PUBLISHED`, `CORRECTION_PUBLISHED`, `ASSIGNMENT_CREATED`,
  `ASSIGNMENT_DUE_REMINDER`, `SESSION_SUMMARY_PUBLISHED`, `ABSENCE_FOLLOWUP_CREATED`,
  `VERSE_ACTIVITY_DEADLINE`, `MEMBERSHIP_CHANGED`, `ROLE_CHANGED`.
  `NotificationOutboxHandler` resolves recipients (active group members, substitutes per
  policy), writes in-app notifications and evaluates per-user channel preferences. Email and
  WhatsApp are optional adapters; delivery attempts record `SENT`/`FAILED`/`SKIPPED`.
  Retryable failures keep the event `PENDING` with exponential backoff until 8 attempts then
  `FAILED`. Admins can list/inspect/retry only `FAILED` events via the admin endpoints.

## Endpoint catalogue

Detailed request/response schemas, enums and validation annotations are in
[`docs/openapi.yaml`](openapi.yaml). `A` = platform admin only. Group access is checked on
every group/session-bound route.

### Identity and users

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/users/me` | Authenticated user | Returns/auto-provisions the caller's profile (`app_user`) mapped by JWT `sub`. |
| `PATCH /api/v1/users/me` | Authenticated user | Update `fullName`, `phone`, `preferredLanguage`, `timezone`; audited `PROFILE_UPDATED`. |
| `PATCH /api/v1/admin/users/{userId}/status` | A | Activate/disable user; calls Keycloak Admin API if enabled; audited `USER_STATUS_CHANGED`. |
| `PATCH /api/v1/admin/users/{userId}/platform-admin` | A | Grant/revoke Keycloak `PLATFORM_ADMIN`; audited `PLATFORM_ROLE_CHANGED`. |
| `POST /api/v1/admin/users` / list endpoints | A | Admin user directory/invitation operations (see OpenAPI; Keycloak admin integration must be enabled). |

### Groups, memberships, substitutes

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/groups` | Authenticated | Paginated visible groups (`status` filter, `sort`). Admins see all; others their memberships. |
| `POST /api/v1/groups` | A | Create group (`201`); audited `GROUP_CREATED`. |
| `GET /api/v1/groups/{groupId}` | Group member/canViewGroup | Record-scoped; `403 GROUP_ACCESS_DENIED` otherwise. |
| `PATCH /api/v1/groups/{groupId}` | Group manager/responsible/admin | Update metadata; audited `GROUP_UPDATED` with before/after. |
| `POST /api/v1/groups/{groupId}/archive` | Group manager/admin | `ACTIVE → ARCHIVED`; audited `GROUP_ARCHIVED`. |
| `POST /api/v1/groups/{groupId}/reactivate` | A or group manager | `ARCHIVED → ACTIVE`; audited `GROUP_REACTIVATED`. |
| `GET /api/v1/groups/{groupId}/members` | canViewGroup / explicit membership permission | List memberships with status/role/validity filters. |
| `POST /api/v1/groups/{groupId}/members` | Explicit membership permission or A | Add `STUDENT`/`TEACHER`/`RESPONSIBLE`; partial unique index prevents >1 active STUDENT per group/user; audited `MEMBERSHIP_ADDED`; outbox `MEMBERSHIP_CHANGED`. |
| `PATCH /api/v1/groups/{groupId}/members/{membershipId}` | Explicit permission/A | Update role/status/validity; audit `MEMBERSHIP_UPDATED`; outbox `MEMBERSHIP_CHANGED`. |
| `DELETE /api/v1/groups/{groupId}/members/{membershipId}` | Explicit permission/A | End membership (`status=ENDED`); audited `MEMBERSHIP_ENDED`. |
| `POST /api/v1/groups/{groupId}/members/{membershipId}/transfer` | A/explicit permission | Transfer student to another group; audited `STUDENT_TRANSFERRED`. |
| `GET/POST /api/v1/groups/{groupId}/substitutes`, `DELETE .../{substituteId}` | Group manager/A | Temporary teacher assignment with `validFrom`/`validUntil`; expired dates grant no access; audited `SUBSTITUTE_ASSIGNED`/`SUBSTITUTE_REMOVED`. |

### Scheduling and sessions

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/groups/{groupId}/schedules` | canViewGroup | List group schedules. |
| `POST /api/v1/groups/{groupId}/schedules` | canTeachGroup/admin | Weekly local-time schedule (`dayOfWeek`, `startTime`, `endTime`, IANA `timezone`, effective range, optional Meet URL). DST-safe recurrence. Audited `SCHEDULE_CREATED`. |
| `PATCH /api/v1/schedules/{scheduleId}` | Group teacher/A | Update; future generation respects effective dates; audited `SCHEDULE_UPDATED`. |
| `GET /api/v1/groups/{groupId}/sessions` | canViewGroup | Paginated sessions; filters `from`, `to`, `status`; sort `scheduledStartAt`. |
| `POST /api/v1/groups/{groupId}/sessions` | canTeachGroup/admin | Create one-off session (`201`); validates start<end, timezone, Meet URL; audited `SESSION_CREATED`; outbox `SESSION_CREATED` on publish or creation per request flags. |
| `GET /api/v1/sessions/{sessionId}` | Visible session participant | Detail; record-scoped. |
| `GET /api/v1/sessions/{sessionId}/workspace` | Visible session participant | Purpose-built session workspace read model: session + group + viewer roles/permissions + Meet URL + Quran refs + readable resources + visible blackboards + attendance/corrections/assignments/verse summaries + `generatedAt`; filters private data by role. |
| `PATCH /api/v1/sessions/{sessionId}` | Session teacher/admin | Edit topic/objectives/time/Meet URL; records change history; audited `SESSION_CHANGED` / `MEET_LINK_CHANGED`; outbox `SESSION_CHANGED` / `MEET_LINK_CHANGED`. |
| `POST /api/v1/sessions/{sessionId}/publish` | Session teacher/admin | Validate + publish; audited `SESSION_PUBLISHED`; outbox `SESSION_PUBLISHED`. |
| `POST /api/v1/sessions/{sessionId}/start` | Session teacher/admin | `→ LIVE`; audited `SESSION_LIVE`. |
| `POST /api/v1/sessions/{sessionId}/cancel` | Session teacher/admin | `→ CANCELLED` with reason; audited `SESSION_CANCELLED`; outbox `SESSION_CANCELLED`. |
| `POST /api/v1/sessions/{sessionId}/complete` | Session teacher/admin | `→ COMPLETED`; audited `SESSION_COMPLETED`. |
| `GET /api/v1/sessions/{sessionId}/history` | Session teacher/admin/responsible | Change history. |
| `GET /api/v1/sessions/{sessionId}/quran-references` | Visible participant | Resolve all Quran references used by the session. |
| `GET/PUT /api/v1/sessions/{sessionId}/summary` | Visible participant / teacher | Read or save post-session summary; saving audited `SESSION_SUMMARY_SAVED`. |
| `POST /api/v1/sessions/{sessionId}/summary/publish` | Session teacher/admin | Publish summary to group; audited `SESSION_SUMMARY_PUBLISHED`; outbox `SESSION_SUMMARY_PUBLISHED`. |

### Quran reader and audio

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/quran/editions` | Authenticated | Published editions; synthetic editions clearly flag `synthetic=true`. |
| `GET /api/v1/quran/editions/{editionId}` | Authenticated | Edition detail + attribution/license metadata. |
| `GET /api/v1/quran/surahs?editionId=` | Authenticated | Surah list for an edition. |
| `GET /api/v1/quran/surahs/{surahNumber}/ayahs?editionId=` | Authenticated | Ayahs in a surah. |
| `GET /api/v1/quran/ayahs/{ayahId}` | Authenticated | Ayah by stable UUID. |
| `GET /api/v1/quran/pages/{pageNumber}?editionId=` | Authenticated | Page + ayah regions; exposes `coordinateSpace` (`NORMALIZED_LINES_15` for line-derived regions) and `normalized` flags. Return `ETag`/cache headers for immutable content where applicable. |
| `GET /api/v1/quran/resolve?editionId=&surah=&ayah=` | Authenticated | Resolve canonical reference to ayah detail/regions. |
| `GET /api/v1/quran/search?editionId=&q=&page=&size=` | Authenticated | Paginated text search; no synthetic generation/normalization of text. |
| `GET/PUT /api/v1/users/me/quran/reading-position` | Authenticated | Last reading position per edition (`surahNumber`, `ayahNumber`, `pageNumber`). |
| `POST /api/v1/admin/quran/imports` | A | Multipart dataset import (provider adapter). Creates dataset version + validation report; audited `QURAN_DATASET_IMPORTED` or `QURAN_DATASET_VALIDATION_FAILED`. Free KFGQPC Warsh v2.1 is auto-imported at startup; manual imports still work for new editions. |
| `GET /api/v1/admin/quran/datasets`, `GET .../{datasetId}` | A | Inspect dataset versions and validation reports. |
| `POST /api/v1/admin/quran/datasets/{datasetId}/publish` | A | Publish validated dataset as edition; blocked on critical errors; audited `QURAN_DATASET_PUBLISHED`. |
| `GET /api/v1/quran/reciters?editionId=` | Authenticated | Active reciters compatible with the edition/riwaya. |
| `GET /api/v1/quran/audio/resolve?editionId=&reciterId=&surah=&fromAyah=&toAyah=` | Authenticated | Playback plan of verified segments with offsets, authorized URLs, `complete`, `missingAyahs`, `nextSegment`; returns `200` with an incomplete plan (`segments: []`, `missingAyahs`) when no verified audio exists for the range rather than `404`. |
| `POST /api/v1/admin/quran/reciters`, `POST .../{reciterId}/active` | A | Manage reciters; audited. |
| `POST/GET /api/v1/admin/quran/audio-attributions`, `POST .../{attributionId}/verify` | A | License/attribution workflow; audited. |
| `POST/GET /api/v1/admin/quran/audio-assets`, `POST .../{assetId}/verify` | A | Verified audio asset metadata/segments; audited. |

### Tajweed rules and recitation corrections

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/tajweed-rules` | Authenticated | Active Tajweed taxonomy (21 seeded rules). |
| `POST /api/v1/admin/tajweed-rules`, `PATCH /api/v1/admin/tajweed-rules/{ruleId}` | A | Manage taxonomy (also available through the recitation admin controller); audited `TAJWEED_RULE_CREATED`/`UPDATED`. |
| `POST /api/v1/sessions/{sessionId}/corrections` | Session teacher/admin | Create correction for a group student; starts `DRAFT`; validates ayah edition and Tajweed rules; audited `CORRECTION_CREATED`. |
| `GET /api/v1/sessions/{sessionId}/corrections` | Session teacher/admin/responsible if policy allows | List visible corrections for session; students never receive other students' data. |
| `GET /api/v1/students/me/corrections?status=` | Student | Caller's published (non-DRAFT) corrections. |
| `GET /api/v1/students/{studentId}/corrections?status=` | Teacher of shared group / authorized responsible | Record-scoped; responsible requires `responsible-can-view-corrections=true`. |
| `GET /api/v1/corrections/{correctionId}` | Teacher/authorized responsible/owner student (non-draft) | `403` for any other student/teacher. |
| `PATCH /api/v1/corrections/{correctionId}` | Owning teacher/admin | Edit draft/notes; audited `CORRECTION_UPDATED`. |
| `POST /api/v1/corrections/{correctionId}/publish` | Owning teacher/admin | `DRAFT → OPEN`, sets `publishedAt`; audited `CORRECTION_PUBLISHED`; outbox `CORRECTION_PUBLISHED` (`correction-published:{id}:1`). |
| `POST /api/v1/corrections/{correctionId}/practice` | Owner student or teacher | `OPEN → PRACTICED` (student may call; records `lastPracticeBy`); invalid in `DRAFT`/`RESOLVED`; audited `CORRECTION_PRACTICED`. |
| `POST /api/v1/corrections/{correctionId}/resolve` | Owning teacher/admin | `OPEN/PRACTICED → RESOLVED`; students cannot resolve; audited `CORRECTION_RESOLVED`. |
| `POST /api/v1/corrections/{correctionId}/reopen` | Owning teacher/admin | `RESOLVED → OPEN`, clears resolution; audited `CORRECTION_REOPENED`. |

### Courses, lessons, quizzes, progress

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/course-templates`, `GET .../{templateId}` | Authenticated | System + custom course templates. |
| `POST /api/v1/course-templates` | Teacher/admin | Create custom template; audited `COURSE_TEMPLATE_CREATED`. |
| `POST /api/v1/groups/{groupId}/courses` | Group teacher/admin | Create a `GROUP`-scoped draft course; audited `COURSE_CREATED`. |
| `GET /api/v1/groups/{groupId}/courses` | canViewGroup | Visible group-scoped + assigned shared-catalog courses (published only for students). |
| `POST /api/v1/courses/from-template` | Teacher/admin | Instantiate a course from a template; audited `COURSE_CREATED_FROM_TEMPLATE`. |
| `GET /api/v1/courses/{courseId}` | canViewGroup/assigned group | Course detail with modules/lessons/blocks as permitted. |
| `PATCH /api/v1/courses/{courseId}` | Course teacher/admin | Update metadata; published version immutable (requires new draft version to edit content); audited `COURSE_UPDATED`. |
| `POST /api/v1/courses/{courseId}/duplicate` | Teacher/admin | Clone course; audited `COURSE_DUPLICATED`. |
| `GET/POST /api/v1/courses/{courseId}/versions`, `POST .../{versionId}/publish` | Teacher/admin | Draft version clone and explicit publish; audited `COURSE_VERSION_CREATED`/`COURSE_VERSION_PUBLISHED`; outbox `COURSE_MATERIAL_PUBLISHED` on publish to groups. |
| `POST /api/v1/courses/{courseId}/publish` | Course teacher/admin | Publish current draft (with validation); same events. |
| `POST /api/v1/courses/{courseId}/assignments`, `GET .../assignments` | Teacher/admin; students see assigned | Assign shared/group course to group(s) with availability window; audited `COURSE_ASSIGNED`; outbox `COURSE_MATERIAL_PUBLISHED` when published. |
| `POST /api/v1/courses/{courseId}/modules`; `PATCH/DELETE /api/v1/course-modules/{moduleId}` | Course teacher/admin | Module CRUD on draft version only; audited. |
| `POST /api/v1/course-modules/{moduleId}/lessons`; `PATCH/DELETE /api/v1/lessons/{lessonId}`; `GET /api/v1/courses/{courseId}/lessons/{lessonId}` | Course teacher/authorized student | Lesson CRUD/structure; audited. |
| `PUT /api/v1/lessons/{lessonId}/blocks` | Course teacher/admin | Replace blocks on draft version; `expectedVersion` via body or `If-Match`; registry of 20 types (`TEXT`, `QURAN_AYAH`, `TAJWEED_RULE`, `IMAGE`, `DIAGRAM`, `YOUTUBE_VIDEO`, `EXTERNAL_VIDEO`, `AUDIO`, `BLACKBOARD_REFERENCE`, `CALLOUT`, `TABS`, `ACCORDION`, `STEPPER`, `FLASHCARD`, `QUIZ`, `REFLECTION`, `ASSIGNMENT`, `FILE_ATTACHMENT`, `RELATED_LESSON`, `SLIDE_BREAK`); max 200 blocks, one QUIZ per lesson; rejects HTML/JS/active URLs and copied Quran text (must reference edition+ayah IDs); audited `LESSON_BLOCKS_REPLACED`. |
| `POST/GET /api/v1/lessons/{lessonId}/progress` | Enrolled student/teacher | Record/read lesson progress; audited/updated idempotently per user+lesson. |
| `POST/GET /api/v1/lessons/{lessonId}/bookmarks`, `DELETE /api/v1/lesson-bookmarks/{bookmarkId}` | Enrolled student | Private student bookmarks. |
| `POST/GET /api/v1/lessons/{lessonId}/notes`, `DELETE /api/v1/lesson-notes/{noteId}` | Enrolled student | Private student notes (never visible to teachers/other students). |
| `PUT/GET /api/v1/lessons/{lessonId}/quiz` | Teacher write; enrolled read | Objective quiz definition (single/multi choice, true/false, short answer) + teacher-reviewed questions; audited `QUIZ_SAVED`. |
| `POST/GET /api/v1/lessons/{lessonId}/quiz-attempts` | Enrolled student | Submit attempt; objective grading automatic, teacher-review flagged; audited `QUIZ_ATTEMPT_SUBMITTED`. |
| `GET /api/v1/quiz-attempts/{attemptId}` | Attempt owner/teacher | Attempt detail; students only own attempts. |
| `POST /api/v1/quiz-attempts/{attemptId}/review` | Teacher/admin | Teacher review/override; audited `QUIZ_ATTEMPT_REVIEWED`. |
| `POST/GET /api/v1/courses/{courseId}/exports` | Teacher/admin | Request async PDF/PPTX export (optional `idempotencyKey`); audited `COURSE_EXPORT_REQUESTED`. |
| `GET /api/v1/course-exports/{jobId}`, `GET .../{jobId}/download` | Requester/authorized teacher | Poll job status; download link is short-lived signed URL; audited `COURSE_EXPORT_DOWNLOAD_LINK_ISSUED`. Worker writes `COURSE_EXPORT_COMPLETED`. |
| `GET /api/v1/courses/{courseId}/analytics` | Teacher/admin/responsible permitted | Course progress/analytics summary. |

### Resources and private storage

| Method Path | Access / purpose | Notes |
|---|---|---|
| `POST /api/v1/resources/upload-intents` | Teacher/admin for group; student only where policy permits own uploads | Validates purpose, allow-listed content type (PDF, PNG/JPEG/WebP, MP3/M4A/OGG/WAV/WebM audio, MP4/WebM video, `text/plain`, PPTX, DOCX; HTML/active markup rejected with `415`), size and optional checksum; returns `resourceId`, `objectKey`, `uploadUrl`, `method`, expiry; audited `RESOURCE_UPLOAD_INTENT_CREATED`. |
| `PUT /api/v1/storage/local/upload?token=` | Signed token (local storage only) | Direct upload target for local storage; token embeds key/purpose/expiry. S3 storage returns a presigned S3 URL instead. |
| `POST /api/v1/resources/{resourceId}/complete` | Upload owner/teacher | Verifies object exists, size, SHA-256 and file signature/markup inspection; moves intent to `AVAILABLE`+`CLEAN` or `REJECTED`; audited `RESOURCE_SCAN_PASSED`/`RESOURCE_SCAN_FAILED`. |
| `GET /api/v1/resources/{resourceId}` | Readable group member / owner / admin | Metadata only; private records never exposed across groups. |
| `GET /api/v1/resources/{resourceId}/download` | Authorized group member; responsible/students according to resource visibility | Returns short-lived signed download URL (`expiresInSeconds`), never a public bucket URL; audited `RESOURCE_DOWNLOAD_LINK_ISSUED`. |
| Background | Worker | Expires stale `PENDING`/intent metadata and rescans stuck `SCANNING` resources. |

### Blackboard

| Method Path | Access / purpose | Notes |
|---|---|---|
| `POST /api/v1/sessions/{sessionId}/blackboards` | Session teacher/admin | Create single-teacher board (`201`); audited `BLACKBOARD_CREATED`. |
| `GET /api/v1/sessions/{sessionId}/blackboards` | Visible participant | List readable boards; visibility filters apply. |
| `GET /api/v1/blackboards/{boardId}` | Visible participant | Board detail with pages + `canEdit` for caller. |
| `POST /api/v1/blackboards/{boardId}/pages` | Board owner/teacher/admin | Add page; audited `BLACKBOARD_PAGE_CREATED`. |
| `PUT /api/v1/blackboard-pages/{pageId}/document` | Board owner/teacher/admin | Save document; body `{document, expectedVersion}`. Document schema `{schemaVersion,width,height,background,items[],quranReference,meta}` validated; mismatch with `currentVersionNumber` → `409 STALE_VERSION`; creates immutable version; audited `BLACKBOARD_DOCUMENT_SAVED`. |
| `GET /api/v1/blackboard-pages/{pageId}` | Visible participant | Page + current document. |
| `GET /api/v1/blackboard-pages/{pageId}/versions` | Visible participant | Version history. |
| `POST /api/v1/blackboard-pages/{pageId}/restore/{versionId}` | Board owner/teacher/admin | Restore by cloning selected version into a new current version (history preserved); audited `BLACKBOARD_VERSION_RESTORED`. |
| `POST /api/v1/blackboard-pages/{pageId}/export?versionId=` | Visible participant | Generate/fetch PNG preview/export stored via private object storage; returns short-lived signed URL; audited `BLACKBOARD_EXPORTED`. |

### Assignments, submissions, verse activities

| Method Path | Access / purpose | Notes |
|---|---|---|
| `POST /api/v1/sessions/{sessionId}/assignments` | Session teacher/admin | Create assignment (optional due date, audio submission flag checked); audited `ASSIGNMENT_CREATED`; outbox `ASSIGNMENT_CREATED`. |
| `GET /api/v1/sessions/{sessionId}/assignments` | Visible participant | Teacher sees all; student sees published relevant assignments. |
| `GET /api/v1/students/me/assignments` | Student | Caller's assignments with latest attempt/status. |
| `GET /api/v1/assignments/{assignmentId}` | Visible participant/teacher | Detail including submissions visibility by role. |
| `POST /api/v1/assignments/{assignmentId}/submissions` | Group student | New submission attempt preserved while latest remains current; audio submissions require `student-audio-submissions-enabled`; validates resource ownership/readability; audited `ASSIGNMENT_SUBMITTED`. |
| `GET /api/v1/assignments/{assignmentId}/submissions` | Teacher/admin | All attempts/submissions; students denied. |
| `GET /api/v1/submissions/{submissionId}` | Owner student or teacher/admin | Record-scoped. |
| `POST /api/v1/submissions/{submissionId}/review` | Teacher/admin | Review/feedback/grade; audited `SUBMISSION_REVIEWED`. |
| `POST /api/v1/sessions/{sessionId}/verse-activities` | Group student | Submit optional "verse that caught my attention" once per student per session (unique); audited `VERSE_ACTIVITY_SUBMITTED`. |
| `GET /api/v1/sessions/{sessionId}/verse-activities` | Student own / teacher / responsible per policy | Teachers see all; responsible requires `responsible-can-review-verse-activity`; audited visibility rules. |
| `GET /api/v1/students/me/verse-activities` | Student | Caller's activities. |
| `GET /api/v1/verse-activities/{activityId}` | Owner student, teacher, permitted responsible/admin | Record-scoped. |
| `PATCH /api/v1/verse-activities/{activityId}` | Owner student (before deadline/not presented) | Update text/reflection/ayah reference; audited `VERSE_ACTIVITY_UPDATED`. |
| `POST /api/v1/verse-activities/{activityId}/review` | Session teacher/admin | Review with feedback; audited `VERSE_ACTIVITY_REVIEWED`. |
| `POST /api/v1/verse-activities/{activityId}/mark-presented` | Session teacher/admin | Mark presented in class; audited `VERSE_ACTIVITY_PRESENTED`. |

### Attendance and absence follow-up

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/sessions/{sessionId}/attendance` | Teacher/responsible/own student view per policy | Session attendance records + summary; students see only own record. |
| `PUT /api/v1/sessions/{sessionId}/attendance` | Teacher/responsible with permission/admin | Bulk mark records (`PRESENT`, `ABSENT`, `LATE`, `EXCUSED`; `PARTIAL` disabled unless `allow-partial-attendance=true`). Only active group students accepted, `groupId`/`studentId` verified server-side; finalized sessions reject edits with `409 INVALID_STATE`; audited `ATTENDANCE_MARKED`. |
| `POST /api/v1/sessions/{sessionId}/attendance/finalize` | Teacher/responsible/admin | Requires complete records for all active students; sets finalized metadata; immutable afterwards; audited `ATTENDANCE_FINALIZED`. |
| `PATCH /api/v1/attendance/{attendanceId}` | Teacher/responsible/admin | Update single record (blocked if finalized); audited `ATTENDANCE_UPDATED`. |
| `GET /api/v1/groups/{groupId}/attendance` | Teacher/responsible/admin | Group attendance overview/summary (filters as per OpenAPI). |
| `POST /api/v1/sessions/{sessionId}/attendance/exports` | Teacher/responsible/admin | Create attendance export (image/PDF as supported), audited `ATTENDANCE_EXPORTED`; absent-name display controlled by `attendance-image-allow-absent-names`. |
| `GET /api/v1/attendance/exports/{exportId}`, `GET .../download` | Same authorized roles | Poll export and obtain short-lived signed download URL; audited `ATTENDANCE_EXPORT_DOWNLOAD_LINK_ISSUED`; never public. |
| `GET /api/v1/groups/{groupId}/absence-followups?status=` | Teacher/responsible/admin | List follow-ups; threshold logic: 3 consecutive absences or 5 within rolling 30 days, excused excluded by default (`app.policy.*`). |
| `POST /api/v1/groups/{groupId}/absence-followups/scan` | Teacher/responsible/admin | Idempotent manual scan; creates unique follow-ups and outbox `ABSENCE_FOLLOWUP_CREATED`; audited system. |
| `PATCH /api/v1/absence-followups/{followupId}` | Teacher/responsible/admin | `OPEN → ACKNOWLEDGED → RESOLVED/DISMISSED`; invalid transitions `409 INVALID_STATE`; audited `ABSENCE_FOLLOWUP_UPDATED`. |

### Notifications and reporting

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/notifications` | Authenticated | Paginated caller notifications (`unreadOnly` filter as per OpenAPI) with `unreadCount` in response. |
| `GET /api/v1/notifications/unread-count` | Authenticated | Caller's unread count. |
| `PATCH /api/v1/notifications/{notificationId}/read` | Owner | Mark one notification read; record-scoped (other users' ids denied/not found). |
| `PATCH /api/v1/notifications/read-all` | Authenticated | Mark all caller's notifications read. |
| `GET /api/v1/users/me/notification-preferences` | Authenticated | Per-type/channel preferences. |
| `PUT /api/v1/users/me/notification-preferences` | Authenticated | Upsert preferences; external channels require `enabled && consentGiven`; in-app preference semantics validated; audited `NOTIFICATION_PREFERENCES_UPDATED`. |
| `GET /api/v1/reports/me` | Authenticated | Caller-scoped learner progress report (attendance, corrections, assignments, verse activities, reading). |
| `GET /api/v1/reports/teacher?groupId=` | Teacher of group/admin | Teacher report for assigned group only. |
| `GET /api/v1/reports/responsible?groupId=` | Responsible of group/admin | Coordination report; respects privacy policy (no private recordings/note leakage). |
| `GET /api/v1/reports/admin` | A | Platform-wide counts/statuses/outbox summary. |
| `GET /api/v1/reports/groups/{groupId}?from=&to=` | Group teacher/responsible/admin | Group report over date range. |

### Administration

| Method Path | Access / purpose | Notes |
|---|---|---|
| `GET /api/v1/admin/audit-events` | A | Filterable paginated audit log (actor, action, target type/id, date range). |
| `GET /api/v1/admin/outbox/events` | A | Inspect outbox events/status/attempts/payload summaries. |
| `GET /api/v1/admin/outbox/summary` | A | Outbox counts by status (pending/processing/processed/failed). |
| `POST /api/v1/admin/outbox/events/{eventId}/retry` | A | Retry only `FAILED` events; resets attempts/status/availability; audited `OUTBOX_EVENT_RETRIED`. |
| `/api/v1/admin/quran/*`, `/api/v1/admin/tajweed-rules/*`, `/api/v1/admin/users/*` | A | See their module sections above. |

### Health and contract endpoints (unauthenticated)

| Method Path | Purpose |
|---|---|
| `GET /actuator/health` (and `/liveness`, `/readiness`) | Health probes on the gateway (`8080`) and on each service (`8101`–`8107`) |
| `GET /v3/api-docs`, `/v3/api-docs.yaml`, `/swagger-ui.html` | Per-service OpenAPI slice and UI, served directly on that service's port (`8101`–`8107`); the merged contract is [`docs/openapi.yaml`](openapi.yaml) |
| `PUT /api/v1/storage/local/upload?token=`, `GET /api/v1/storage/local/download?token=` | Token-authorized local object transfer through the gateway (local storage mode only) |

Authentication endpoints (unauthenticated, CSRF-protected for POST):

| Method Path | Purpose |
|---|---|
| `POST /api/v1/auth/login` | Body `{email, password}`; sets HttpOnly session cookies; `204` on success, `401` on bad credentials. |
| `POST /api/v1/auth/register` | Body `{email, fullName, password}`; creates the Keycloak user, signs in, sets cookies; `204`; `409` if email exists. |
| `POST /api/v1/auth/logout` | Ends the Keycloak session and clears cookies; `204`. |
| `GET /api/v1/auth/session` | Returns `{authenticated, subject, email, fullName, roles}`; `authenticated=false` when signed out. |

## Frontend integration notes

- Use the OpenAPI contract for DTO shapes and enums; treat `synthetic-test-*` editions as
  non-Quranic test fixtures and display their synthetic marker.
- Arabic UI is expected; timestamps are ISO-8601 instants in UTC, dates use the group/user
  timezone context where exposed. IDs are UUID strings.
- For polling async jobs: course exports, attendance exports, and notification inbox as
  appropriate. For private files, always call the API to obtain a fresh short-lived signed
  URL right before use rather than storing URLs.
- Map `ProblemDetails.code` to localized UI messages; show `traceId` in support/error UI.
