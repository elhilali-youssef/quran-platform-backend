-- Schema owned by classroom-service (database per service). Generated from the original monolith schema.
create table absence_followups (
        consecutive_absences integer not null,
        rolling_absences integer not null,
        threshold_used integer not null,
        window_days integer not null,
        created_at timestamp(6) with time zone not null,
        detected_at timestamp(6) with time zone not null,
        handled_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid,
        group_id uuid not null,
        handled_by uuid,
        id uuid not null,
        student_id uuid not null,
        status varchar(20) not null check (status in ('OPEN','ACKNOWLEDGED','RESOLVED','DISMISSED')),
        trigger_type varchar(20) not null check (trigger_type in ('CONSECUTIVE','ROLLING')),
        resolution_note varchar(2000),
        dedupe_key varchar(255) not null unique,
        evidence_json jsonb not null,
        primary key (id)
    );

create table attendance_exports (
        created_at timestamp(6) with time zone not null,
        generated_at timestamp(6) with time zone not null,
        size_bytes bigint,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        group_id uuid not null,
        id uuid not null,
        requested_by uuid not null,
        session_id uuid not null,
        status varchar(20),
        format varchar(40),
        content_type varchar(100),
        checksum_sha256 varchar(120),
        object_key varchar(500),
        error_message varchar(2000),
        primary key (id)
    );

create table attendance_records (
        created_at timestamp(6) with time zone not null,
        recorded_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        group_id uuid not null,
        id uuid not null,
        recorded_by uuid not null,
        session_id uuid not null,
        student_id uuid not null,
        updated_by uuid,
        status varchar(20) not null check (status in ('PRESENT','LATE','ABSENT','EXCUSED','PARTIAL')),
        note varchar(1000),
        primary key (id),
        constraint uq_attendance_session_student unique (session_id, student_id)
    );

create table audit_events (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        actor_id uuid,
        id uuid not null,
        correlation_id varchar(100),
        ip_address varchar(100),
        target_type varchar(100) not null,
        action varchar(120) not null,
        reason varchar(1000),
        actor_subject varchar(255),
        after_json jsonb,
        before_json jsonb,
        target_id varchar(255),
        primary key (id)
    );

create table group_schedules (
        active boolean not null,
        effective_from date,
        effective_until date,
        end_time time(6) not null,
        start_time time(6) not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid not null,
        day_of_week varchar(16) not null check (day_of_week in ('MONDAY','TUESDAY','WEDNESDAY','THURSDAY','FRIDAY','SATURDAY','SUNDAY')),
        group_id uuid not null,
        id uuid not null,
        timezone varchar(64) not null,
        default_topic varchar(300),
        meet_url varchar(500),
        primary key (id),
        constraint uq_group_schedule_identity unique (group_id, day_of_week, start_time, effective_from)
    );

create table outbox_events (
        attempts integer not null,
        available_at timestamp(6) with time zone not null,
        created_at timestamp(6) with time zone not null,
        processed_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        status varchar(20) not null check (status in ('PENDING','PROCESSING','PROCESSED','FAILED')),
        event_type varchar(80) not null,
        aggregate_id varchar(120) not null,
        aggregate_type varchar(120) not null,
        last_error varchar(2000),
        idempotency_key varchar(255) not null unique,
        payload_json jsonb not null,
        primary key (id)
    );

create table session_change_history (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        changed_by uuid not null,
        id uuid not null,
        session_id uuid not null,
        change_type varchar(40) not null,
        reason varchar(1000),
        after_json jsonb,
        before_json jsonb,
        primary key (id)
    );

create table session_quran_references (
        ayah_number integer not null,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        ayah_id uuid not null,
        edition_id uuid not null,
        id uuid not null,
        session_id uuid not null,
        note varchar(1000),
        primary key (id)
    );

create table session_summaries (
        created_at timestamp(6) with time zone not null,
        published_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid not null,
        id uuid not null,
        published_by uuid,
        session_id uuid not null unique,
        status varchar(20) not null check (status in ('DRAFT','PUBLISHED')),
        lesson_notes text,
        summary_text text not null,
        primary key (id)
    );

create table sessions (
        verse_activity_enabled boolean not null,
        attendance_finalized_at timestamp(6) with time zone,
        cancelled_at timestamp(6) with time zone,
        created_at timestamp(6) with time zone not null,
        published_at timestamp(6) with time zone,
        scheduled_end_at timestamp(6) with time zone not null,
        scheduled_start_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        verse_activity_deadline timestamp(6) with time zone,
        version bigint not null,
        attendance_finalized_by uuid,
        created_by uuid not null,
        group_id uuid not null,
        id uuid not null,
        schedule_id uuid,
        status varchar(20) not null check (status in ('PLANNED','PUBLISHED','LIVE','COMPLETED','CANCELLED')),
        timezone varchar(64) not null,
        topic varchar(300),
        meet_url varchar(500),
        cancellation_reason varchar(1000),
        objectives varchar(4000),
        generation_key varchar(255) unique,
        meet_space_resource_name varchar(255),
        primary key (id)
    );

create table verse_activities (
        ayah_number integer not null,
        presented_order integer,
        status_version integer not null,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        presented_at timestamp(6) with time zone,
        reviewed_at timestamp(6) with time zone,
        submitted_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        ayah_id uuid not null,
        edition_id uuid not null,
        group_id uuid not null,
        id uuid not null,
        presented_by uuid,
        reviewed_by uuid,
        session_id uuid not null,
        student_id uuid not null,
        status varchar(20) not null check (status in ('SUBMITTED','REVIEWED','PRESENTED')),
        reflection_text text,
        speech_text text,
        teacher_feedback text,
        primary key (id),
        constraint uq_verse_activity_session_student unique (session_id, student_id)
    );

create table verse_activity_status_history (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        activity_id uuid not null,
        changed_by uuid not null,
        id uuid not null,
        from_status varchar(30),
        to_status varchar(30) not null,
        note varchar(2000),
        primary key (id)
    );

create index idx_absence_followups_student 
       on absence_followups (student_id, status, created_at);

create index idx_absence_followups_group 
       on absence_followups (group_id, status);

create index idx_attendance_exports_session 
       on attendance_exports (session_id);

create index idx_attendance_exports_group 
       on attendance_exports (group_id);

create index idx_attendance_session_status 
       on attendance_records (session_id, status);

create index idx_attendance_student_session 
       on attendance_records (student_id, session_id);

create index idx_attendance_group 
       on attendance_records (group_id);

create index idx_outbox_status_available 
       on outbox_events (status, available_at);

create index idx_outbox_aggregate 
       on outbox_events (aggregate_type, aggregate_id);

create index idx_sessions_group_scheduled 
       on sessions (group_id, scheduled_start_at);

create index idx_sessions_scheduled 
       on sessions (scheduled_start_at, status);

create index idx_verse_activities_session 
       on verse_activities (session_id, created_at);

create index idx_verse_activities_student 
       on verse_activities (student_id);

create index idx_verse_history_activity 
       on verse_activity_status_history (activity_id, created_at);
