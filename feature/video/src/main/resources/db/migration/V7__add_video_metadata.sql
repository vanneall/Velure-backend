ALTER TABLE videos
    ADD COLUMN title VARCHAR(255),
    ADD COLUMN description TEXT NOT NULL DEFAULT '',
    ADD COLUMN release_year INTEGER,
    ADD COLUMN age_rating INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN genres JSONB NOT NULL DEFAULT '[]'::jsonb,
    ADD COLUMN tags JSONB NOT NULL DEFAULT '[]'::jsonb;

UPDATE videos
SET title = regexp_replace(original_name, '\.[^.]+$', ''),
    release_year = EXTRACT(YEAR FROM created_at)::INTEGER;

ALTER TABLE videos
    ALTER COLUMN title SET NOT NULL,
    ALTER COLUMN release_year SET NOT NULL,
    ADD CONSTRAINT ck_videos_title_not_blank CHECK (btrim(title) <> ''),
    ADD CONSTRAINT ck_videos_release_year CHECK (release_year BETWEEN 1888 AND 2100),
    ADD CONSTRAINT ck_videos_age_rating_non_negative CHECK (age_rating >= 0),
    ADD CONSTRAINT ck_videos_genres_array CHECK (jsonb_typeof(genres) = 'array'),
    ADD CONSTRAINT ck_videos_tags_array CHECK (jsonb_typeof(tags) = 'array');

CREATE INDEX idx_videos_title_trgm
    ON videos USING GIN (lower(title) gin_trgm_ops);
