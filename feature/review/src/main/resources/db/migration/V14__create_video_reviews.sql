CREATE TABLE video_reviews (
    id UUID NOT NULL,
    user_id UUID NOT NULL,
    video_id UUID NOT NULL,
    rating SMALLINT NOT NULL,
    comment VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_video_reviews PRIMARY KEY (id),
    CONSTRAINT uq_video_reviews_user_video UNIQUE (user_id, video_id),
    CONSTRAINT fk_video_reviews_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_video_reviews_video FOREIGN KEY (video_id) REFERENCES videos (id) ON DELETE CASCADE,
    CONSTRAINT ck_video_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_video_reviews_comment_length CHECK (comment IS NULL OR char_length(comment) <= 255)
);

CREATE INDEX idx_video_reviews_video_updated_at
    ON video_reviews (video_id, updated_at DESC);

CREATE INDEX idx_video_reviews_user
    ON video_reviews (user_id);
