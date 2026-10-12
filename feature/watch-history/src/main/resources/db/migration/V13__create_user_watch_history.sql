CREATE TABLE user_watch_history (
    user_id UUID NOT NULL,
    video_id UUID NOT NULL,
    position_seconds BIGINT NOT NULL DEFAULT 0,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_user_watch_history PRIMARY KEY (user_id, video_id),
    CONSTRAINT fk_user_watch_history_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_watch_history_video FOREIGN KEY (video_id) REFERENCES videos (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_watch_history_position_non_negative CHECK (position_seconds >= 0),
    CONSTRAINT ck_user_watch_history_completed_at CHECK (
        (completed = FALSE AND completed_at IS NULL)
        OR (completed = TRUE AND completed_at IS NOT NULL)
    )
);

CREATE INDEX idx_user_watch_history_user_updated_at
    ON user_watch_history (user_id, updated_at DESC);

CREATE INDEX idx_user_watch_history_video
    ON user_watch_history (video_id);
