ALTER TABLE videos
    ADD COLUMN purpose VARCHAR(16) NOT NULL DEFAULT 'FILM',
    ADD COLUMN teaser_video_id UUID REFERENCES videos(id) ON DELETE SET NULL,
    ADD COLUMN teaser_youtube_url TEXT;

ALTER TABLE videos
    ADD CONSTRAINT ck_videos_purpose CHECK (purpose IN ('FILM', 'TEASER')),
    ADD CONSTRAINT ck_videos_teaser_source CHECK (teaser_video_id IS NULL OR teaser_youtube_url IS NULL);

CREATE INDEX idx_videos_teasers ON videos (created_at DESC, id)
    WHERE purpose = 'FILM' AND (teaser_video_id IS NOT NULL OR teaser_youtube_url IS NOT NULL);
