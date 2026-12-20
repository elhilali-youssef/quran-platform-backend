ALTER TABLE verse_activities
    ADD COLUMN activity_type varchar(30) NOT NULL DEFAULT 'TADABBUR';

ALTER TABLE verse_activities
    ADD CONSTRAINT ck_verse_activity_type CHECK (activity_type IN ('TADABBUR', 'AYAH_STOPPED_ME'));

ALTER TABLE verse_activities
    ADD COLUMN definitions_json jsonb;

ALTER TABLE verse_activities
    ADD COLUMN sections_json jsonb;
