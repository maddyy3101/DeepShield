-- The two existing V2 migrations must be resolved separately before Flyway can apply V3.
ALTER TABLE videos ADD COLUMN media_type VARCHAR(10) NOT NULL DEFAULT 'VIDEO';
