-- Schema owned by learning-service (database per service). Generated from the original monolith schema.
create table assignment_submission_reviews (
        score integer,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        reviewer_id uuid not null,
        submission_id uuid not null,
        decision varchar(30) not null check (decision in ('SUBMITTED','REVIEWING','CHANGES_REQUESTED','REVIEWED')),
        feedback text,
        primary key (id)
    );

create table assignment_submissions (
        attempt_number integer not null,
        current boolean not null,
        late boolean not null,
        score integer,
        created_at timestamp(6) with time zone not null,
        last_reviewed_at timestamp(6) with time zone,
        submitted_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        assignment_id uuid not null,
        audio_resource_id uuid,
        group_id uuid not null,
        id uuid not null,
        last_reviewed_by uuid,
        recitation_submission_id uuid,
        resource_id uuid,
        student_id uuid not null,
        status varchar(20) not null check (status in ('SUBMITTED','REVIEWING','CHANGES_REQUESTED','REVIEWED')),
        last_feedback varchar(2000),
        acknowledgement_note text,
        text_content text,
        primary key (id),
        constraint uq_assignment_student_attempt unique (assignment_id, student_id, attempt_number)
    );

create table assignments (
        allow_late_submissions boolean not null,
        ayah_number integer,
        max_attempts integer not null,
        range_end_ayah_number integer,
        range_end_surah_number integer,
        surah_number integer,
        created_at timestamp(6) with time zone not null,
        due_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_lesson_id uuid,
        created_by uuid not null,
        edition_id uuid,
        group_id uuid not null,
        id uuid not null,
        session_id uuid,
        tajweed_rule_id uuid,
        status varchar(20) not null check (status in ('PUBLISHED','ARCHIVED')),
        submission_type varchar(30) not null check (submission_type in ('TEXT','FILE','AUDIO','ACKNOWLEDGEMENT')),
        title varchar(250) not null,
        instructions text not null,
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

create table blackboard_pages (
        current_version_number integer not null,
        order_index integer not null,
        created_at timestamp(6) with time zone not null,
        current_version_created_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        board_id uuid not null,
        current_version_created_by uuid,
        current_version_id uuid,
        id uuid not null,
        title varchar(250) not null,
        primary key (id)
    );

create table blackboard_versions (
        version_number integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid not null,
        id uuid not null,
        page_id uuid not null,
        preview_object_key varchar(500),
        document_json jsonb not null,
        primary key (id),
        constraint uq_blackboard_page_version unique (page_id, version_number)
    );

create table blackboards (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid not null,
        group_id uuid not null,
        id uuid not null,
        owner_id uuid not null,
        session_id uuid not null,
        status varchar(20) not null check (status in ('ACTIVE','ARCHIVED')),
        visibility varchar(20) not null check (visibility in ('PRIVATE','CLASS')),
        title varchar(250) not null,
        primary key (id)
    );

create table correction_status_history (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        changed_by uuid not null,
        correction_id uuid not null,
        id uuid not null,
        from_status varchar(30),
        to_status varchar(30) not null,
        note text,
        primary key (id)
    );

create table course_export_jobs (
        progress integer not null,
        completed_at timestamp(6) with time zone,
        created_at timestamp(6) with time zone not null,
        started_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_id uuid not null,
        course_version_id uuid not null,
        id uuid not null,
        requested_by uuid not null,
        format varchar(20) not null check (format in ('PDF','PPTX')),
        status varchar(20) not null check (status in ('PENDING','PROCESSING','COMPLETED','FAILED')),
        error_code varchar(120),
        idempotency_key varchar(128),
        output_content_type varchar(200),
        output_object_key varchar(500),
        error_message varchar(2000),
        primary key (id)
    );

create table course_group_assignments (
        available_from date,
        available_until date,
        assigned_at timestamp(6) with time zone not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        assigned_by uuid not null,
        course_id uuid not null,
        course_version_id uuid not null,
        group_id uuid not null,
        id uuid not null,
        primary key (id),
        constraint uq_course_version_group unique (course_version_id, group_id)
    );

create table course_lessons (
        duration_minutes integer,
        order_index integer not null,
        content_version bigint not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_id uuid not null,
        course_module_id uuid not null,
        id uuid not null,
        status varchar(20) not null,
        title varchar(250) not null,
        objectives_json jsonb,
        primary key (id)
    );

create table course_modules (
        order_index integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_version_id uuid not null,
        id uuid not null,
        title varchar(250) not null,
        primary key (id)
    );

create table course_templates (
        schema_version integer not null,
        system boolean not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        locale varchar(10) not null,
        created_by uuid,
        id uuid not null,
        status varchar(20) not null check (status in ('ACTIVE','ARCHIVED')),
        level varchar(30) not null,
        category varchar(60) not null,
        template_key varchar(100) not null unique,
        title varchar(250) not null,
        thumbnail_key varchar(500),
        description varchar(2000),
        default_content_json jsonb not null,
        primary key (id)
    );

create table course_versions (
        content_schema_version integer not null,
        version_number integer not null,
        created_at timestamp(6) with time zone not null,
        published_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_id uuid not null,
        created_by uuid not null,
        id uuid not null,
        published_by uuid,
        status varchar(20) not null check (status in ('DRAFT','PUBLISHED','ARCHIVED')),
        primary key (id),
        constraint uq_course_version_number unique (course_id, version_number)
    );

create table courses (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        created_by uuid not null,
        current_version_id uuid,
        group_id uuid,
        id uuid not null,
        owner_id uuid not null,
        source_template_id uuid,
        status varchar(20) not null check (status in ('DRAFT','PUBLISHED','ARCHIVED')),
        scope_type varchar(30) not null check (scope_type in ('GROUP','SHARED_CATALOG')),
        title varchar(250) not null,
        description varchar(4000),
        metadata_json jsonb,
        primary key (id)
    );

create table lesson_blocks (
        order_index integer not null,
        schema_version integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        lesson_id uuid not null,
        type varchar(40) not null,
        content_json jsonb not null,
        settings_json jsonb,
        primary key (id)
    );

create table lesson_bookmarks (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        block_id uuid,
        id uuid not null,
        lesson_id uuid not null,
        user_id uuid not null,
        label varchar(200),
        last_location_json jsonb,
        primary key (id)
    );

create table lesson_progress (
        progress_percent integer not null,
        completed_at timestamp(6) with time zone,
        created_at timestamp(6) with time zone not null,
        started_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_id uuid not null,
        id uuid not null,
        lesson_id uuid not null,
        user_id uuid not null,
        status varchar(20) not null check (status in ('NOT_STARTED','IN_PROGRESS','COMPLETED')),
        last_location_json jsonb,
        primary key (id),
        constraint uq_lesson_progress_user_lesson unique (user_id, lesson_id)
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

create table quiz_answers (
        awarded_points integer,
        correct boolean,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        attempt_id uuid not null,
        id uuid not null,
        question_id uuid not null,
        feedback varchar(2000),
        response_json jsonb,
        primary key (id)
    );

create table quiz_attempts (
        auto_score integer not null,
        max_score integer not null,
        score integer not null,
        created_at timestamp(6) with time zone not null,
        reviewed_at timestamp(6) with time zone,
        submitted_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_id uuid not null,
        id uuid not null,
        lesson_id uuid not null,
        quiz_id uuid not null,
        reviewed_by uuid,
        student_id uuid not null,
        status varchar(20) not null check (status in ('SUBMITTED','REVIEWED')),
        feedback varchar(2000),
        primary key (id)
    );

create table quiz_questions (
        order_index integer not null,
        points integer not null,
        teacher_reviewed boolean not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        quiz_id uuid not null,
        type varchar(30) not null check (type in ('SINGLE_CHOICE','MULTIPLE_CHOICE','TRUE_FALSE','SHORT_ANSWER')),
        prompt varchar(2000) not null,
        correct_answer_json jsonb,
        options_json jsonb,
        primary key (id)
    );

create table quizzes (
        passing_score_percent integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        course_id uuid not null,
        created_by uuid not null,
        id uuid not null,
        lesson_id uuid not null,
        title varchar(250) not null,
        primary key (id),
        constraint uq_quiz_lesson unique (lesson_id)
    );

create table recitation_corrections (
        ayah_number integer not null,
        range_end_ayah_number integer,
        range_end_surah_number integer,
        status_version integer not null,
        surah_number integer not null,
        created_at timestamp(6) with time zone not null,
        last_practice_at timestamp(6) with time zone,
        published_at timestamp(6) with time zone,
        resolved_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        ayah_id uuid not null,
        created_by uuid not null,
        edition_id uuid not null,
        group_id uuid not null,
        id uuid not null,
        last_modified_by uuid,
        last_practice_by uuid,
        published_by uuid,
        resolved_by uuid,
        session_id uuid not null,
        student_id uuid not null,
        tajweed_rule_id uuid,
        status varchar(20) not null check (status in ('DRAFT','OPEN','PRACTICED','RESOLVED')),
        explanation text,
        observation text not null,
        practice_recommendation text,
        primary key (id)
    );

create table recitation_submission_reviews (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        recitation_submission_id uuid not null,
        reviewer_id uuid not null,
        status varchar(30) not null,
        feedback text,
        primary key (id)
    );

create table recitation_submissions (
        consent_confirmed boolean not null,
        current boolean not null,
        duration_seconds integer,
        created_at timestamp(6) with time zone not null,
        reviewed_at timestamp(6) with time zone,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        assignment_id uuid not null,
        group_id uuid not null,
        id uuid not null,
        resource_id uuid not null,
        reviewed_by uuid,
        student_id uuid not null,
        submission_id uuid not null,
        status varchar(20) not null,
        feedback text,
        primary key (id)
    );

create table resource_attachments (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        attached_by uuid not null,
        id uuid not null,
        resource_id uuid not null,
        target_id uuid not null,
        target_type varchar(60) not null,
        primary key (id)
    );

create table resources (
        created_at timestamp(6) with time zone not null,
        scan_started_at timestamp(6) with time zone,
        scanned_at timestamp(6) with time zone,
        size_bytes bigint not null,
        updated_at timestamp(6) with time zone not null,
        upload_confirmed_at timestamp(6) with time zone,
        upload_expires_at timestamp(6) with time zone,
        uploaded_at timestamp(6) with time zone,
        version bigint not null,
        created_by uuid not null,
        group_id uuid,
        id uuid not null,
        owner_id uuid not null,
        scan_status varchar(20) not null check (scan_status in ('NOT_STARTED','PENDING','CLEAN','REJECTED')),
        status varchar(30) not null check (status in ('AWAITING_UPLOAD','SCANNING','AVAILABLE','REJECTED','EXPIRED')),
        purpose varchar(40) not null check (purpose in ('COURSE_MATERIAL','STUDENT_SUBMISSION','RECITATION_AUDIO','GENERAL')),
        checksum_sha256 varchar(64),
        content_type varchar(150) not null,
        title varchar(250) not null,
        original_filename varchar(300) not null,
        object_key varchar(500) not null unique,
        scan_detail varchar(1000),
        description varchar(2000),
        primary key (id)
    );

create table student_lesson_notes (
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        lesson_id uuid not null,
        user_id uuid not null,
        visibility varchar(20) not null check (visibility in ('PRIVATE')),
        note_text text not null,
        primary key (id)
    );

create table tajweed_rules (
        active boolean not null,
        sort_order integer not null,
        created_at timestamp(6) with time zone not null,
        updated_at timestamp(6) with time zone not null,
        version bigint not null,
        id uuid not null,
        parent_id uuid,
        taxonomy_version varchar(20) not null,
        category varchar(80),
        code varchar(80) not null unique,
        name_ar varchar(200) not null,
        name_en varchar(200),
        name_fr varchar(200),
        description varchar(2000),
        primary key (id)
    );

create index idx_submission_reviews_submission 
       on assignment_submission_reviews (submission_id, created_at);

create index idx_submissions_assignment_student 
       on assignment_submissions (assignment_id, student_id);

create index idx_submissions_student 
       on assignment_submissions (student_id, created_at);

create index idx_submissions_status 
       on assignment_submissions (status);

create index idx_assignments_group 
       on assignments (group_id, status);

create index idx_assignments_session 
       on assignments (session_id);

create index idx_assignments_due 
       on assignments (due_at);

create index idx_blackboard_pages_board 
       on blackboard_pages (board_id, order_index);

create index idx_blackboard_versions_page 
       on blackboard_versions (page_id, version_number);

create index idx_blackboards_session 
       on blackboards (session_id);

create index idx_correction_history_correction 
       on correction_status_history (correction_id, created_at);

create index idx_course_export_jobs_status 
       on course_export_jobs (status, created_at);

create index idx_course_export_jobs_course 
       on course_export_jobs (course_id);

create index idx_course_assignments_group 
       on course_group_assignments (group_id);

create index idx_course_assignments_course 
       on course_group_assignments (course_id);

create index idx_course_lessons_module 
       on course_lessons (course_module_id, order_index);

create index idx_course_lessons_course 
       on course_lessons (course_id);

create index idx_course_modules_version 
       on course_modules (course_version_id, order_index);

create index idx_courses_group 
       on courses (group_id, status);

create index idx_courses_owner 
       on courses (owner_id);

create index idx_lesson_blocks_lesson 
       on lesson_blocks (lesson_id, order_index);

create index idx_lesson_bookmarks_user_lesson 
       on lesson_bookmarks (user_id, lesson_id);

create index idx_outbox_status_available 
       on outbox_events (status, available_at);

create index idx_outbox_aggregate 
       on outbox_events (aggregate_type, aggregate_id);

create index idx_quiz_answers_attempt 
       on quiz_answers (attempt_id);

create index idx_quiz_attempts_quiz_student 
       on quiz_attempts (quiz_id, student_id);

create index idx_quiz_attempts_lesson 
       on quiz_attempts (lesson_id);

create index idx_quiz_questions_quiz 
       on quiz_questions (quiz_id, order_index);

create index idx_corrections_student_status 
       on recitation_corrections (student_id, status, created_at);

create index idx_corrections_session 
       on recitation_corrections (session_id);

create index idx_corrections_group 
       on recitation_corrections (group_id);

create index idx_recitation_reviews_submission 
       on recitation_submission_reviews (recitation_submission_id, created_at);

create index idx_recitation_submissions_assignment 
       on recitation_submissions (assignment_id, student_id);

create index idx_recitation_submissions_student 
       on recitation_submissions (student_id, created_at);

create index idx_resource_attachments_target 
       on resource_attachments (target_type, target_id);

create index idx_resource_attachments_resource 
       on resource_attachments (resource_id);

create index idx_resources_group_purpose 
       on resources (group_id, purpose, status);

create index idx_resources_owner 
       on resources (owner_id);

create index idx_lesson_notes_user_lesson 
       on student_lesson_notes (user_id, lesson_id);

create index idx_tajweed_rules_parent 
       on tajweed_rules (parent_id);
