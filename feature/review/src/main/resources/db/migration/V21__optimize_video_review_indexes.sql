DROP INDEX IF EXISTS idx_video_reviews_video_updated_at;
DROP INDEX IF EXISTS idx_video_reviews_user;

CREATE INDEX idx_video_reviews_video_created_at_id
    ON video_reviews (video_id, created_at DESC, id DESC);
