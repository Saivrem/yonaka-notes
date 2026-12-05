CREATE TABLE recent (path TEXT PRIMARY KEY, uuid TEXT NOT NULL, cover BLOB NOT NULL, opened INTEGER NOT NULL);
INSERT INTO recent VALUES ('note.tif', 'old-id', x'00', 1);
