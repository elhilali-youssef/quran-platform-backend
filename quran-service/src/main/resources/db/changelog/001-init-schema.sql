-- Schema owned by quran-service (database per service). Generated from the original monolith schema.
create table audio_assets (
        ayah_end integer not null,
        ayah_start integer not null,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        duration_ms bigint,
        updated_at timestamp(6) with time zone not null,
        verified_at timestamp(6) with time zone,
        version bigint not null,
        attribution_id uuid,
        created_by uuid not null,
        edition_id uuid,
        id uuid not null,
        reciter_id uuid not null,
        riwayah_id uuid not null,
        verified_by uuid,
        format varchar(20) not null,
        verification_status varchar(20) not null check (verification_status in ('PENDING','VERIFIED','REJECTED')),
        checksum_sha256 varchar(64),
        license_name varchar(200) not null,
        title varchar(300),
        object_key varchar(500),
        external_url varchar(1000),
        license_url varchar(1000),
        verification_notes varchar(1000),
        attribution varchar(2000) not null,
        primary key (id)
    );

create table audio_segments (
        ayah_number integer not null,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        end_offset_ms bigint not null,
        start_offset_ms bigint not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        asset_id uuid not null,
        edition_id uuid,
        id uuid not null,
        reciter_id uuid not null,
        riwayah_id uuid not null,
        segment_url varchar(1000),
        primary key (id),
        constraint uq_audio_segment_asset_ayah unique (asset_id, surah_number, ayah_number)
    );

create table audio_source_attributions (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        verified_at timestamp(6) with time zone,
        version bigint not null,
        created_by uuid not null,
        id uuid not null,
        verified_by uuid,
        license_name varchar(200) not null,
        source_name varchar(200) not null,
        license_url varchar(1000),
        source_url varchar(1000),
        attribution_text varchar(2000) not null,
        notes varchar(2000),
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

create table ayah_page_regions (
        height float(53) not null,
        line_index integer,
        normalized boolean not null,
        region_index integer not null,
        width float(53) not null,
        x float(53) not null,
        y float(53) not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        ayah_id uuid not null,
        id uuid not null,
        page_id uuid not null,
        primary key (id),
        constraint uq_ayah_page_region unique (ayah_id, page_id, region_index)
    );

create table mushaf_pages (
        height integer,
        page_number integer not null,
        width integer,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        edition_id uuid not null,
        id uuid not null,
        checksum_sha256 varchar(64),
        coordinate_space varchar(80) not null,
        image_object_key varchar(500),
        primary key (id),
        constraint uq_mushaf_page unique (edition_id, page_number)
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

create table quran_ayahs (
        ayah_number integer not null,
        juz integer,
        line_end integer,
        line_start integer,
        page_end integer,
        page_start integer,
        surah_number integer not null,
        dataset_version_id uuid not null,
        edition_id uuid not null,
        id uuid not null,
        search_text text not null,
        source_metadata_json jsonb,
        text text not null,
        primary key (id),
        constraint uq_quran_ayah unique (edition_id, surah_number, ayah_number)
    );

create table quran_dataset_versions (
        page_count integer not null,
        surah_count integer not null,
        synthetic boolean not null,
        total_ayahs integer not null,
        created_at timestamp(6) with time zone not null,
        imported_at timestamp(6) with time zone not null,
        published_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        edition_id uuid not null,
        id uuid not null,
        imported_by uuid not null,
        published_by uuid,
        status varchar(20) not null check (status in ('DRAFT','VALIDATED','PUBLISHED','ARCHIVED','FAILED')),
        source_format varchar(60) not null,
        checksum_sha256 varchar(64) not null,
        source_version varchar(100),
        version_label varchar(120) not null,
        license_name varchar(200) not null,
        source_name varchar(200) not null,
        license_url varchar(1000),
        source_url varchar(1000),
        attribution varchar(2000) not null,
        validation_report_json jsonb,
        primary key (id)
    );

create table quran_editions (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid,
        id uuid not null,
        riwayah_id uuid not null,
        status varchar(20) not null check (status in ('DRAFT','PUBLISHED','ARCHIVED')),
        code varchar(120) not null unique,
        name varchar(250) not null,
        description varchar(2000),
        primary key (id)
    );

create table quran_reading_positions (
        ayah_number integer not null,
        page_number integer,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        edition_id uuid not null,
        id uuid not null,
        user_id uuid not null,
        primary key (id),
        constraint uq_reading_position_user_edition unique (user_id, edition_id)
    );

create table quran_riwayat (
        active boolean not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        code varchar(40) not null unique,
        name_ar varchar(120) not null,
        name_en varchar(120) not null,
        description varchar(1000),
        primary key (id)
    );

create table quran_surahs (
        ayah_count integer not null,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        edition_id uuid not null,
        id uuid not null,
        name_ar varchar(200) not null,
        name_en varchar(200),
        primary key (id),
        constraint uq_quran_surah unique (edition_id, surah_number)
    );

create table reciters (
        active boolean not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        code varchar(80) not null unique,
        name_ar varchar(200) not null,
        name_en varchar(200) not null,
        description varchar(2000),
        primary key (id)
    );

create index idx_audio_assets_lookup 
       on audio_assets (edition_id, riwayah_id, surah_number, ayah_start, ayah_end);

create index idx_audio_assets_reciter 
       on audio_assets (reciter_id, surah_number);

create index idx_audio_segments_lookup 
       on audio_segments (edition_id, reciter_id, surah_number, ayah_number);

create index idx_audio_segments_riwayah 
       on audio_segments (riwayah_id, surah_number, ayah_number);

create index idx_ayah_region_page 
       on ayah_page_regions (page_id);

create index idx_ayah_region_ayah 
       on ayah_page_regions (ayah_id);

create index idx_outbox_status_available 
       on outbox_events (status, available_at);

create index idx_outbox_aggregate 
       on outbox_events (aggregate_type, aggregate_id);

create index idx_quran_ayah_edition_surah 
       on quran_ayahs (edition_id, surah_number, ayah_number);

create index idx_quran_ayah_search 
       on quran_ayahs (edition_id, search_text);
