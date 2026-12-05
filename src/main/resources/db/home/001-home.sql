CREATE TABLE IF NOT EXISTS recent (
    path TEXT PRIMARY KEY,
    uuid TEXT NOT NULL,
    cover BLOB NOT NULL,
    opened INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS notebook_position (
    uuid TEXT PRIMARY KEY NOT NULL,
    page_index INTEGER NOT NULL CHECK (page_index >= 0)
);

PRAGMA user_version = 1;
