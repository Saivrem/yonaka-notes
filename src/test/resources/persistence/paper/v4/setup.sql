ALTER TABLE paper ADD COLUMN annotation TEXT;
CREATE INDEX paper_by_preset ON paper(preset);
PRAGMA user_version = 4;
