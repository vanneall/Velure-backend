CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_videos_original_name_trgm
    ON videos USING GIN (lower(original_name) gin_trgm_ops);
