-- Schema owned by notification-service (database per service). Generated from the original monolith schema.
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

create table notification_delivery_attempts (
        attempt_number integer not null,
        attempted_at timestamp(6) with time zone,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        notification_id uuid not null,
        user_id uuid not null,
        channel varchar(20) not null check (channel in ('IN_APP','EMAIL','WHATSAPP')),
        status varchar(20) not null check (status in ('SENT','FAILED','SKIPPED')),
        error_message varchar(1000),
        provider_reference varchar(255),
        primary key (id)
    );

create table notification_preferences (
        consent_given boolean not null,
        enabled boolean not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        user_id uuid not null,
        channel varchar(20) not null check (channel in ('IN_APP','EMAIL','WHATSAPP')),
        notification_type varchar(60) not null,
        primary key (id),
        constraint uq_notification_pref unique (user_id, notification_type, channel)
    );

create table notifications (
        in_app_visible boolean not null,
        created_at timestamp(6) with time zone not null,
        read_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        user_id uuid not null,
        type varchar(60) not null,
        title varchar(250) not null,
        body varchar(2000) not null,
        data_json jsonb,
        idempotency_key varchar(255) not null unique,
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

create index idx_delivery_attempts_notification 
       on notification_delivery_attempts (notification_id, channel);

create index idx_delivery_attempts_user 
       on notification_delivery_attempts (user_id, created_at);

create index idx_notification_prefs_user 
       on notification_preferences (user_id);

create index idx_notifications_user_read_created 
       on notifications (user_id, read_at, created_at);

create index idx_notifications_user_created 
       on notifications (user_id, created_at);

create index idx_outbox_status_available 
       on outbox_events (status, available_at);

create index idx_outbox_aggregate 
       on outbox_events (aggregate_type, aggregate_id);
