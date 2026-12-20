-- Schema owned by access-service (database per service). Generated from the original monolith schema.
create table app_user (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        preferred_language varchar(10) not null,
        id uuid not null,
        status varchar(20) not null check (status in ('ACTIVE','SUSPENDED','DEACTIVATED')),
        phone varchar(40),
        timezone varchar(64) not null,
        full_name varchar(200) not null,
        email varchar(320) unique,
        keycloak_subject varchar(255) not null unique,
        primary key (id)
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

create table group_memberships (
        valid_from date not null,
        valid_until date,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid,
        group_id uuid not null,
        id uuid not null,
        user_id uuid not null,
        role varchar(20) not null check (role in ('STUDENT','TEACHER','RESPONSIBLE')),
        status varchar(20) not null check (status in ('ACTIVE','SUSPENDED','ENDED')),
        primary key (id)
    );

create table groups (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        status varchar(20) not null check (status in ('ACTIVE','ARCHIVED')),
        code varchar(60) unique,
        timezone varchar(64) not null,
        name varchar(200) not null,
        description varchar(2000),
        primary key (id)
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

create table substitute_teacher_assignments (
        valid_from date not null,
        valid_until date not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid,
        group_id uuid not null,
        id uuid not null,
        user_id uuid not null,
        primary key (id)
    );

create index idx_outbox_status_available 
       on outbox_events (status, available_at);

create index idx_outbox_aggregate 
       on outbox_events (aggregate_type, aggregate_id);

-- Enforce at most one active STUDENT membership per user and group (history rows may remain ENDED/SUSPENDED)
create unique index uq_group_membership_active_student
    on group_memberships (group_id, user_id)
    where role = 'STUDENT' and status = 'ACTIVE';
