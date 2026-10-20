CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_actors_full_name_trgm
    ON actors USING GIN (lower(full_name) gin_trgm_ops);
