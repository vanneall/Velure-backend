CREATE TABLE genres (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_genres_name_not_blank CHECK (btrim(name) <> '')
);

CREATE UNIQUE INDEX uk_genres_name_lower ON genres (lower(name));

INSERT INTO genres (id, name, created_at, updated_at)
SELECT gen_random_uuid(), genre_name, now(), now()
FROM (
    SELECT DISTINCT btrim(jsonb_array_elements_text(genres)) AS genre_name
    FROM videos
    UNION
    SELECT unnest(ARRAY[
        'Документальный', 'Путешествия', 'Фантастика', 'Триллер',
        'Драма', 'Мелодрама', 'Комедия', 'Приключения'
    ])
) source
WHERE genre_name <> ''
ON CONFLICT (lower(name)) DO NOTHING;

CREATE TABLE video_genres (
    video_id UUID NOT NULL REFERENCES videos(id) ON DELETE CASCADE,
    genre_id UUID NOT NULL REFERENCES genres(id) ON DELETE CASCADE,
    PRIMARY KEY (video_id, genre_id)
);

INSERT INTO video_genres (video_id, genre_id)
SELECT DISTINCT video.id, genre.id
FROM videos video
CROSS JOIN LATERAL jsonb_array_elements_text(video.genres) stored_genre(name)
JOIN genres genre ON lower(genre.name) = lower(btrim(stored_genre.name));

ALTER TABLE videos DROP COLUMN genres;

CREATE INDEX idx_video_genres_genre_id ON video_genres (genre_id);
