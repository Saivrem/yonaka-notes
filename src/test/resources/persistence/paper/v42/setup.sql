ALTER TABLE paper ADD COLUMN annotation TEXT DEFAULT 'new format';
CREATE TABLE pragma_user_version (user_version INTEGER);
INSERT INTO pragma_user_version VALUES (0);
PRAGMA user_version = 42;
