CREATE TRIGGER protect BEFORE DELETE ON recent
BEGIN
    SELECT RAISE(ABORT, 'fixture rejected recent deletion');
END;
