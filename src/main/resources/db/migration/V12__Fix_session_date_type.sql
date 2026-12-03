-- V11 used DATE type for rehearsal_sessions.date but the Exposed model
-- and the rest of the codebase use VARCHAR(10) for date fields.
-- Convert to VARCHAR(10) to match the existing convention.
ALTER TABLE rehearsal_sessions ALTER COLUMN date TYPE VARCHAR(10) USING date::VARCHAR(10);
