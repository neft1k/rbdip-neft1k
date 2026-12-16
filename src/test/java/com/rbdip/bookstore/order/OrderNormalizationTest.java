package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class OrderNormalizationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void migratesExistingOrdersAndItemsWithoutLosingTheirData() {
        var dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        var migrations = Flyway.configure().dataSource(dataSource).locations("classpath:db/migration");
        var jdbc = new JdbcTemplate(dataSource);
        migrations.target("1").load().migrate();
        insertLegacyOrders(jdbc);

        migrations.target("2").load().migrate();

        List<Long> customers = jdbc.queryForList("SELECT customer_id FROM orders ORDER BY id", Long.class);
        assertThat(customers).hasSize(3);
        assertThat(customers.get(0)).isEqualTo(customers.get(1)).isNotEqualTo(customers.get(2));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForList("SELECT address FROM customers WHERE full_name = 'Anna'", String.class))
                .containsExactlyInAnyOrder("Moscow", null);

        List<MigratedItem> items = jdbc.query("""
                SELECT oi.order_id, oi.quantity, p.name, p.price
                FROM order_items oi JOIN products p ON p.id = oi.product_id
                ORDER BY oi.id
                """, (row, index) -> new MigratedItem(
                row.getLong("order_id"), row.getInt("quantity"), row.getString("name"), row.getBigDecimal("price")));
        assertThat(items).containsExactly(
                new MigratedItem(1L, 2, "Existing", new BigDecimal("50.00")),
                new MigratedItem(1L, 1, "Updated", new BigDecimal("70.00")),
                new MigratedItem(2L, 3, "Removed", new BigDecimal("12.30")),
                new MigratedItem(3L, 4, "Removed", new BigDecimal("12.30")));

        assertThat(jdbc.queryForObject("SELECT product_id FROM order_items WHERE id = 1", Long.class))
                .isEqualTo(1L);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM products WHERE name = 'Removed'", Long.class))
                .isEqualTo(1L);
    }

    private static void insertLegacyOrders(JdbcTemplate jdbc) {
        jdbc.execute("""
                INSERT INTO products (name, price, description) VALUES
                    ('Existing', 50.00, 'first edition'),
                    ('Existing', 50.00, 'second edition'),
                    ('Updated', 99.00, NULL);
                INSERT INTO orders (customer_full_name, customer_address, customer_phone) VALUES
                    ('Anna', 'Moscow', NULL),
                    ('Anna', 'Moscow', NULL),
                    ('Anna', NULL, NULL);
                INSERT INTO order_items (order_id, product_name, product_price, quantity) VALUES
                    (1, 'Existing', 50.00, 2),
                    (1, 'Updated', 70.00, 1),
                    (2, 'Removed', 12.30, 3),
                    (3, 'Removed', 12.30, 4);
                """);
    }

    private record MigratedItem(long orderId, int quantity, String name, BigDecimal price) {
    }
}
