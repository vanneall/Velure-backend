CREATE TABLE user_watch_later (
    user_id UUID NOT NULL,
    video_id UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_user_watch_later PRIMARY KEY (user_id, video_id),
    CONSTRAINT fk_user_watch_later_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_watch_later_video FOREIGN KEY (video_id) REFERENCES videos (id) ON DELETE CASCADE
);

CREATE INDEX idx_user_watch_later_user_created_at
    ON user_watch_later (user_id, created_at DESC);

CREATE INDEX idx_user_watch_later_video
    ON user_watch_later (video_id);
