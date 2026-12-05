CREATE TABLE paper (document TEXT, page INTEGER, preset TEXT, PRIMARY KEY(document, page));
INSERT INTO paper VALUES ('00000000-0000-0000-0000-000000000001', 0, 'RULED');
PRAGMA user_version = 1;
