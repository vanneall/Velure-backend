DELETE FROM genres genre
WHERE genre.name IN (
    'Документальный',
    'Путешествия',
    'Фантастика',
    'Триллер',
    'Драма',
    'Мелодрама',
    'Комедия',
    'Приключения'
)
AND NOT EXISTS (
    SELECT 1
    FROM video_genres video_genre
    WHERE video_genre.genre_id = genre.id
);
