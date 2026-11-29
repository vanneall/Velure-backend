ALTER TABLE users
    ADD COLUMN avatar_object_key VARCHAR(1024),
    ADD COLUMN wallpaper_url VARCHAR(2048),
    ADD COLUMN wallpaper_object_key VARCHAR(1024);
