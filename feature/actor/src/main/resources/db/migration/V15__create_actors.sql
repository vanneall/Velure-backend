CREATE TABLE actors (
    id UUID NOT NULL,
    full_name VARCHAR(255) NOT NULL,
    birth_year INTEGER NOT NULL,
    country VARCHAR(100) NOT NULL,
    biography VARCHAR(5000) NOT NULL DEFAULT '',
    avatar_url VARCHAR(2048),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_actors PRIMARY KEY (id),
    CONSTRAINT ck_actors_birth_year CHECK (birth_year BETWEEN 1800 AND 2100)
);

CREATE TABLE actor_videos (
    actor_id UUID NOT NULL,
    video_id UUID NOT NULL,
    CONSTRAINT pk_actor_videos PRIMARY KEY (actor_id, video_id),
    CONSTRAINT fk_actor_videos_actor FOREIGN KEY (actor_id) REFERENCES actors (id) ON DELETE CASCADE,
    CONSTRAINT fk_actor_videos_video FOREIGN KEY (video_id) REFERENCES videos (id) ON DELETE CASCADE
);

CREATE INDEX idx_actors_full_name_lower ON actors (lower(full_name));
CREATE INDEX idx_actor_videos_video ON actor_videos (video_id);
