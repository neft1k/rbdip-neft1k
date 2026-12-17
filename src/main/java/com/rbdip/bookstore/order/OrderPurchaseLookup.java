package com.rbdip.bookstore.order;

import com.rbdip.bookstore.purchase.PurchaseLookup;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class OrderPurchaseLookup implements PurchaseLookup {

    private final JdbcTemplate jdbcTemplate;

    OrderPurchaseLookup(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean hasPurchase(Long productId, String customerName) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM order_items item
                    JOIN orders o ON o.id = item.order_id
                    JOIN customers c ON c.id = o.customer_id
                    JOIN split_customer_name(?) AS names USING (first_name, last_name)
                    WHERE item.product_id = ?
                )
                """, Boolean.class, customerName, productId));
    }
}
