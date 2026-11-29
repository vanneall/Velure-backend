CREATE INDEX idx_video_reviews_user_updated_at_id
    ON video_reviews (user_id, updated_at DESC, id DESC);
