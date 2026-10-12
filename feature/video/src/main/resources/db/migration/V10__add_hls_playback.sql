ALTER TABLE videos
    DROP CONSTRAINT ck_videos_status,
    DROP CONSTRAINT ck_videos_upload_id_by_status;

ALTER TABLE videos
    ADD COLUMN hls_manifest_object_key VARCHAR(512),
    ADD CONSTRAINT ck_videos_status
        CHECK (status IN ('UPLOADING', 'PROCESSING', 'READY', 'FAILED')),
    ADD CONSTRAINT ck_videos_upload_id_by_status CHECK (
        (status = 'UPLOADING' AND s3_upload_id IS NOT NULL)
        OR (status IN ('PROCESSING', 'READY', 'FAILED') AND s3_upload_id IS NULL)
    );

CREATE UNIQUE INDEX uk_videos_hls_manifest_object_key
    ON videos (hls_manifest_object_key)
    WHERE hls_manifest_object_key IS NOT NULL;
