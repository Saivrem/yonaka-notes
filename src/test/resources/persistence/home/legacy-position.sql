CREATE TABLE notebook_position (
    uuid TEXT PRIMARY KEY NOT NULL,
    page_index INTEGER NOT NULL CHECK (page_index >= 0)
);
INSERT INTO notebook_position VALUES ('00000000-0000-0000-0000-000000000001', 2);
