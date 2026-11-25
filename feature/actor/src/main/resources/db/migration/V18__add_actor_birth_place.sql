ALTER TABLE actors RENAME COLUMN country TO birth_country;
ALTER TABLE actors ALTER COLUMN birth_country DROP NOT NULL;
ALTER TABLE actors ADD COLUMN birth_city VARCHAR(100);
ALTER TABLE actors ADD CONSTRAINT ck_actors_birth_city_requires_country
    CHECK (birth_city IS NULL OR birth_country IS NOT NULL);
