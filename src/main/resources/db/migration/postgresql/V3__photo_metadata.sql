-- Capture time (EXIF DateTimeOriginal, camera local time) and all metadata of the uploaded file as JSON
ALTER TABLE photos ADD COLUMN taken_at TIMESTAMP NULL;
ALTER TABLE photos ADD COLUMN metadata_json JSONB NULL;
