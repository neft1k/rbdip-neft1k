UPDATE customers AS c
SET (first_name, last_name) = (
    SELECT names.first_name, names.last_name
    FROM split_customer_name(c.full_name) AS names
)
WHERE c.first_name IS NULL OR c.last_name IS NULL;

ALTER TABLE customers
    VALIDATE CONSTRAINT customers_first_name_present,
    VALIDATE CONSTRAINT customers_last_name_present,
    VALIDATE CONSTRAINT customers_name_length;
