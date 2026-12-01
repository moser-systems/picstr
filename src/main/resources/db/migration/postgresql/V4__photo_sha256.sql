-- SHA-256 (hex) of the uploaded file, to skip uploads of a file that is already stored
ALTER TABLE photos ADD COLUMN sha256 VARCHAR(64) NULL;
CREATE INDEX idx_photos_sha256 ON photos (sha256);
