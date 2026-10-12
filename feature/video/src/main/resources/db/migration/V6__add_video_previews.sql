ALTER TABLE videos
    ADD COLUMN preview_object_key VARCHAR(512),
    ADD COLUMN preview_status VARCHAR(32) NOT NULL DEFAULT 'PENDING';

ALTER TABLE videos
    ADD CONSTRAINT ck_videos_preview_status
        CHECK (preview_status IN ('PENDING', 'READY', 'FAILED')),
    ADD CONSTRAINT ck_videos_preview_key_by_status
        CHECK (
            (preview_status = 'READY' AND preview_object_key IS NOT NULL)
            OR (preview_status IN ('PENDING', 'FAILED') AND preview_object_key IS NULL)
        );

CREATE UNIQUE INDEX uk_videos_preview_object_key
    ON videos (preview_object_key)
    WHERE preview_object_key IS NOT NULL;
