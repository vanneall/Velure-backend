CREATE TABLE videos (
    id UUID PRIMARY KEY,
    object_key VARCHAR(512) NOT NULL,
    s3_upload_id VARCHAR(512),
    original_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_videos_object_key UNIQUE (object_key),
    CONSTRAINT ck_videos_size_bytes_positive CHECK (size_bytes > 0),
    CONSTRAINT ck_videos_status CHECK (status IN ('UPLOADING', 'READY', 'FAILED')),
    CONSTRAINT ck_videos_upload_id_by_status CHECK (
        (status = 'UPLOADING' AND s3_upload_id IS NOT NULL)
        OR (status IN ('READY', 'FAILED') AND s3_upload_id IS NULL)
    )
);

CREATE INDEX idx_videos_status ON videos (status);
