-- Capture time (EXIF DateTimeOriginal, camera local time) and all metadata of the uploaded file as JSON.
-- DATETIME, not TIMESTAMP: a wall-clock time without time zone conversion, also before 1970.
ALTER TABLE photos ADD COLUMN taken_at DATETIME NULL;
ALTER TABLE photos ADD COLUMN metadata_json JSON NULL;
