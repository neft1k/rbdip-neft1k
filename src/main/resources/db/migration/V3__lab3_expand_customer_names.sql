CREATE FUNCTION split_customer_name(full_name TEXT)
RETURNS TABLE (first_name TEXT, last_name TEXT)
LANGUAGE sql IMMUTABLE STRICT
AS $$
    SELECT COALESCE(parts[1], full_name), COALESCE(parts[2], '')
    FROM (SELECT regexp_match(full_name, '^( *[^ ]+) (.+)$') AS parts) AS parsed;
$$;

CREATE FUNCTION sync_customer_names()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.first_name IS NULL
            OR NEW.last_name IS NULL
            OR (TG_OP = 'UPDATE' AND NEW.full_name IS DISTINCT FROM OLD.full_name) THEN
        SELECT names.first_name, names.last_name INTO NEW.first_name, NEW.last_name
        FROM split_customer_name(NEW.full_name) AS names;
    ELSE
        NEW.full_name := NEW.first_name
            || CASE WHEN NEW.last_name = '' THEN '' ELSE ' ' || NEW.last_name END;
    END IF;
    RETURN NEW;
END;
$$;

ALTER TABLE customers
    ADD COLUMN first_name VARCHAR(255),
    ADD COLUMN last_name VARCHAR(255),
    ADD CONSTRAINT customers_first_name_present CHECK (first_name IS NOT NULL) NOT VALID,
    ADD CONSTRAINT customers_last_name_present CHECK (last_name IS NOT NULL) NOT VALID,
    ADD CONSTRAINT customers_name_length CHECK (
        char_length(first_name) + char_length(last_name)
        + CASE WHEN last_name = '' THEN 0 ELSE 1 END <= 255
    ) NOT VALID;

CREATE TRIGGER customers_sync_names
    BEFORE INSERT OR UPDATE ON customers
    FOR EACH ROW EXECUTE FUNCTION sync_customer_names();
