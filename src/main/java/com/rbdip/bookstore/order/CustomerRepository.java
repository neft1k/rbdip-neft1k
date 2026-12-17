package com.rbdip.bookstore.order;

import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class CustomerRepository {

    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;

    CustomerRepository(JdbcTemplate jdbcTemplate, EntityManager entityManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
    }

    Customer findOrCreate(String fullName, String address, String phone) {
        Long id = jdbcTemplate.query("""
                INSERT INTO customers (first_name, last_name, address, phone)
                SELECT first_name, last_name, ?, ? FROM split_customer_name(?)
                ON CONFLICT DO NOTHING
                RETURNING id
                """, result -> result.next() ? result.getLong("id") : null, address, phone, fullName);
        if (id == null) {
            id = jdbcTemplate.queryForObject("""
                    SELECT c.id
                    FROM customers c
                    JOIN split_customer_name(?) AS names USING (first_name, last_name)
                    WHERE c.address IS NOT DISTINCT FROM ?
                      AND c.phone IS NOT DISTINCT FROM ?
                    """, Long.class, fullName, address, phone);
        }
        return entityManager.getReference(Customer.class, id);
    }
}
