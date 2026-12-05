CREATE TABLE IF NOT EXISTS imports (
    sha256 TEXT PRIMARY KEY,
    document TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS paper (
    document TEXT NOT NULL,
    page INTEGER NOT NULL,
    preset TEXT NOT NULL,
    PRIMARY KEY (document, page)
);

CREATE TABLE IF NOT EXISTS notebook_paper (
    document TEXT PRIMARY KEY,
    preset TEXT NOT NULL
);

PRAGMA user_version = 2;
