ALTER TABLE paper ADD COLUMN annotation TEXT DEFAULT '';
UPDATE paper SET annotation = 'future data';
PRAGMA user_version = 3;
