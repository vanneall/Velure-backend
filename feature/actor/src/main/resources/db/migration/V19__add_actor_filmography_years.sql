ALTER TABLE actors ADD COLUMN filmography_started_year INTEGER;
ALTER TABLE actors ADD COLUMN filmography_ended_year INTEGER;
ALTER TABLE actors ADD CONSTRAINT ck_actors_filmography_years_order
    CHECK (filmography_started_year IS NULL OR filmography_ended_year IS NULL
        OR filmography_started_year <= filmography_ended_year);
