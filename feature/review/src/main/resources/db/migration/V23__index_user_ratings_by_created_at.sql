DROP INDEX IF EXISTS idx_video_reviews_user_updated_at_id;

CREATE INDEX idx_video_reviews_user_created_at_id
    ON video_reviews (user_id, created_at DESC, id DESC);
