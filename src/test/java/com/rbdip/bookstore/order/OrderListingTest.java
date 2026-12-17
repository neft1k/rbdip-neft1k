package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class OrderListingTest extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void loadsCustomersAndItemsInOneQueryIncludingOrdersWithoutItems() {
        Long firstBook = createProduct("Clean Code");
        Long secondBook = createProduct("Refactoring");
        var request = new CreateOrderRequest("Anna Sidorova", "Moscow", null, "regular", null,
                List.of(new CreateOrderRequest.Item(firstBook, 1),
                        new CreateOrderRequest.Item(secondBook, 2)));
        var creation = restTemplate.postForEntity("/orders", request, CreatedResponse.class);
        assertThat(creation.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long orderId = creation.getBody().id();
        Long emptyOrderId = jdbcTemplate.queryForObject("""
                INSERT INTO orders (customer_id)
                SELECT customer_id FROM orders WHERE id = ?
                RETURNING id
                """, Long.class, orderId);

        var statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        var response = restTemplate.exchange("/orders", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<OrderResponse>>() {});

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(
                new OrderResponse(orderId, "Anna Sidorova", "new",
                        List.of(new ItemResponse("Clean Code", 1), new ItemResponse("Refactoring", 2))),
                new OrderResponse(emptyOrderId, "Anna Sidorova", "new", List.of()));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    private Long createProduct(String name) {
        var response = restTemplate.postForEntity(
                "/products", Map.of("name", name, "price", "19.99"), CreatedResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().id();
    }

    private record CreatedResponse(Long id) {
    }

    private record OrderResponse(Long id, String customerFullName, String status, List<ItemResponse> items) {
    }

    private record ItemResponse(String productName, int quantity) {
    }
}
