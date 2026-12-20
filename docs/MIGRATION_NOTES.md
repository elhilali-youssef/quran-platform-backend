# Database Migration Notes

The platform runs as **microservices**: each service owns its PostgreSQL schema and its
Liquibase changelog, and Hibernate only validates the result (`ddl-auto=validate`). No service
reads or writes another service's tables; cross-service reads go through internal HTTP APIs.

## Database ownership

| Service (database) | Owned tables (plus the shared infrastructure tables) |
|---|---|
| `access-service` (`quran_access`) | `app_user`, `groups`, `group_memberships`, `substitute_teacher_assignments` |
| `quran-service` (`quran_quran`) | `quran_riwayat`, `quran_editions`, `quran_surahs`, `quran_ayahs`, `ayah_page_regions`, `mushaf_pages`, `quran_dataset_versions`, `quran_reading_positions`, `reciters`, `audio_source_attributions`, `audio_assets`, `audio_segments` |
| `learning-service` (`quran_learning`) | `resources`, `resource_attachments`, `course_templates`, `courses`, `course_versions`, `course_group_assignments`, `course_modules`, `course_lessons`, `lesson_blocks`, `lesson_progress`, `lesson_bookmarks`, `student_lesson_notes`, `quizzes`, `quiz_questions`, `quiz_answers`, `quiz_attempts`, `course_export_jobs`, `blackboards`, `blackboard_pages`, `blackboard_versions`, `tajweed_rules`, `recitation_corrections`, `correction_status_history`, `recitation_submissions`, `recitation_submission_reviews`, `assignments`, `assignment_submissions`, `assignment_submission_reviews` |
| `classroom-service` (`quran_classroom`) | `group_schedules`, `sessions`, `session_change_history`, `session_quran_references`, `session_summaries`, `attendance_records`, `attendance_exports`, `absence_followups`, `verse_activities`, `verse_activity_status_history` |
| `notification-service` (`quran_notification`) | `notifications`, `notification_preferences`, `notification_delivery_attempts` |
| `reporting-service` (`quran_reporting`) | read-only aggregator; no domain tables (schema validated, shared tables present) |
| `admin-service` (`quran_admin`) | read-only aggregator plus local audit/outbox administration; no domain tables |

`audit_events` and `outbox_events` are **shared infrastructure tables replicated in every
service database** (owned by `platform-data`). Each service writes audit/outbox rows
transactionally in its own database and exposes them to admin/reporting through
`AuditOutboxInternalController` (`/internal/v1/outbox/**`, `/internal/v1/audit-events`).
`AdminInternalClient` aggregates the per-service summaries/feeds, tolerates individual service
outages and falls back across services when retrying an outbox event by id.

The original monolith schema (`001-init-schema.sql`) was split by table ownership: each
`<service>/src/main/resources/db/changelog/` contains its own `001-init-schema.sql` and
`db.changelog-master.yaml`. `classroom-service` additionally owns
`002-verse-activity-details.sql`. PostgreSQL init for local Docker creates all seven databases
via `infra/postgres/init-databases.sql`.

## Changesets

| Service / changeset | Description |
|---|---|
| every service `001-init-schema` | Initial schema for the tables owned by that service (constraints, indexes, and partial unique index `uq_group_membership_active_student` in access-service). Also creates `audit_events` and `outbox_events`. |
| `classroom-service 002-verse-activity-details` | Adds `activity_type`, `definitions_json`, `sections_json` and check constraint to `verse_activities`. |

No cross-service foreign keys exist; identifiers that refer to another service's aggregate
(e.g. `sessions.group_id`, `notification user_id`) are indexed UUID columns validated through
internal APIs. Within a service, the split schema preserved the original foreign keys and
constraints.

## Rollback

Each `001-init-schema` changeset declares an explicit Liquibase rollback:

```sql
DROP SCHEMA public CASCADE;
CREATE SCHEMA public;
```

This is intentionally destructive for bootstrap-only schemas. To roll back a single service
database, target its `001-init-schema` changeset. `002-verse-activity-details` has a
column/constraint `ALTER TABLE ... DROP` rollback. In any environment with real data, **take a
backup before rollback** and prefer restoring a snapshot. Future changesets must be additive
and backward-compatible (expand → migrate → contract), scoped to the owning service, and each
must declare its own non-destructive rollback rather than reusing the bootstrap rollback.

## Adding new migrations

1. Add a new SQL or YAML changeset in the **owning service's**
   `<service>/src/main/resources/db/changelog/` after its existing changesets (never edit an applied
   changeset, and never add another service's tables to a changelog).
2. Use `timestamp with time zone` for timestamps, `uuid` primary keys, and `jsonb` for
   documented JSON structures. New JPA `@JdbcTypeCode(SqlTypes.JSON)` fields require a matching
   `jsonb` column.
3. Make schema changes expand/contract when zero-downtime deployment matters; add nullable
   columns first, backfill in batches, then enforce constraints.
4. Update entities in that service and run the full reactor test suite; each service's
   integration tests start an embedded PostgreSQL instance, apply the service changelog and
   validate its JPA schema (`ContextSmokeTest`).
5. Document the changeset and rollback here. Never read another service's tables directly from
   a repository/entity; add or extend an internal API + client if a new cross-service query is
   needed.

## Data seeding vs migrations

Seed data is **not** baked into migrations. Idempotent `ApplicationRunner` seeders run in the
services that own the data, isolated per step:

- **quran-service** (`QuranStartupSeeder`): `WARSH` riwaya metadata; the free KFGQPC Uthmanic
  Warsh v2.1 edition (`kfgqpc-warsh-v2-1`), imported and published at startup from the
  checksum-verified quran.ws mirror when `app.quran.auto-import-free-warsh=true` (default);
  free EveryAyah.com Warsh recitation audio (Abdul Basit, Ibrahim Al-Dosary and Yassin
  Al-Jazaery; per-ayah MP3) for the free Warsh edition when
  `app.quran.auto-import-free-warsh-audio=true` (default): Abdul Basit skips surahs 26 and 67
  because of ayah-numbering mismatch; the Hafs-numbered Al-Dosary and Al-Jazaery folders are
  mapped 1:1 through the bundled Warsh→Hafs ayah map (quran-ws/quran-text, CC BY 4.0),
  seeding 6,019 ayahs across 113 surahs as contiguous runs and skipping 195 split, merged,
  shifted or unnumbered ayahs, which are reported as `missingAyahs` on a `200` incomplete
  playback plan; optional `synthetic-test-v1` edition only when
  `app.quran.allow-synthetic-provider=true`, clearly marked synthetic/non-Quranic.
- **learning-service** (`LearningStartupSeeder`): 21 canonical Tajweed taxonomy rules
  (Arabic/English names, hierarchy, version `1.0`) and 12 system course templates.

No Quranic text is committed to the repository or inserted by migrations. Imported Quran
datasets are stored as data rows with checksum, license, attribution and validation report,
and are published explicitly.

## Conventions

- All `BaseEntity` tables have `created_at`, `updated_at` (`timestamp(6) with time zone not null`),
  `version bigint not null` (optimistic locking).
- `quran_ayahs` uses stable UUIDs derived from `editionCode:surah:ayah`, not a `BaseEntity`.
- Table `app_user` stores application users mapped by immutable Keycloak `sub`; no passwords.
- `quran-service` caches downloaded Quran datasets under `APP_QURAN_WARSH_CACHE_DIR` (mounted
  as `quran-data:/data/quran-sources` in Docker Compose).
