ALTER TABLE customers
    ALTER COLUMN first_name SET NOT NULL,
    ALTER COLUMN last_name SET NOT NULL;

DROP TRIGGER customers_sync_names ON customers;

ALTER TABLE customers
    DROP COLUMN full_name,
    DROP CONSTRAINT customers_first_name_present,
    DROP CONSTRAINT customers_last_name_present;

DROP FUNCTION sync_customer_names();
