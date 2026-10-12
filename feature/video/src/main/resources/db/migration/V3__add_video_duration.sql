ALTER TABLE videos
    ADD COLUMN duration_seconds BIGINT;

ALTER TABLE videos
    ADD CONSTRAINT ck_videos_duration_seconds_non_negative
        CHECK (duration_seconds IS NULL OR duration_seconds >= 0);
