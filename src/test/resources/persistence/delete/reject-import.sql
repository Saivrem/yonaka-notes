CREATE TRIGGER protect_import BEFORE DELETE ON imports
BEGIN
    SELECT RAISE(ABORT, 'fixture rejected import deletion');
END;
