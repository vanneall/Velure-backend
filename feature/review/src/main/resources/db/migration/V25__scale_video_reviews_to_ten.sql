ALTER TABLE video_reviews
    DROP CONSTRAINT ck_video_reviews_rating;

UPDATE video_reviews
SET rating = rating * 2;

ALTER TABLE video_reviews
    ADD CONSTRAINT ck_video_reviews_rating CHECK (rating BETWEEN 1 AND 10);
