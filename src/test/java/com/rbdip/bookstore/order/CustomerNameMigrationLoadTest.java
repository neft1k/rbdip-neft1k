package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.flyway.target=5",
    "spring.jpa.properties.hibernate.generate_statistics=false",
    "logging.level.com.rbdip.bookstore.order.OrderConfirmationSender=WARN"
})
class CustomerNameMigrationLoadTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private TestRestTemplate api;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void servesOrderReadsAndWritesWhileContractMigrationRuns() throws Exception {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5_000);
        requestFactory.setReadTimeout(10_000);
        api.getRestTemplate().setRequestFactory(requestFactory);

        Long productId = createProduct();
        var legacyOrder = order("Мадонна", productId);
        jdbc.update("INSERT INTO customers (full_name, address) VALUES (?, ?)",
                legacyOrder.customerFullName(), legacyOrder.customerAddress());
        createOrder(legacyOrder);
        assertThat(jdbc.queryForObject("SELECT last_name FROM customers WHERE full_name = ?", String.class,
                legacyOrder.customerFullName())).isEmpty();

        var currentOrder = order("  Анна  Мария Петрова ", productId);
        createOrder(currentOrder);
        assertThat(jdbc.queryForObject("SELECT full_name FROM customers WHERE first_name = ?", String.class, "  Анна"))
                .isEqualTo(currentOrder.customerFullName());

        runContractWithTraffic(currentOrder);

        createOrder(legacyOrder);
        assertListed(legacyOrder.customerFullName());
        assertListed(currentOrder.customerFullName());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Long.class)).isEqualTo(2L);
    }

    private void runContractWithTraffic(CreateOrderRequest request) throws Exception {
        var requestsReady = new CountDownLatch(2);
        var running = new AtomicBoolean(true);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var reads = workers.submit(() -> issueRequests(running, requestsReady,
                    () -> assertListed(request.customerFullName())));
            var writes = workers.submit(() -> issueRequests(running, requestsReady, () -> createOrder(request)));
            try {
                assertThat(requestsReady.await(10, TimeUnit.SECONDS)).isTrue();
                Flyway.configure().dataSource(dataSource).target("6").load().migrate();
            } finally {
                running.set(false);
            }
            assertThat(reads.get(15, TimeUnit.SECONDS)).isPositive();
            assertThat(writes.get(15, TimeUnit.SECONDS)).isPositive();
        }
    }

    private static int issueRequests(AtomicBoolean running, CountDownLatch ready, Runnable request) {
        request.run();
        ready.countDown();
        int completed = 1;
        while (running.get() && !Thread.currentThread().isInterrupted()) {
            request.run();
            completed++;
        }
        return completed;
    }

    private Long createProduct() {
        var response = api.postForEntity("/products", Map.of("name", "Book", "price", "19.99"), ProductResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        return response.getBody().id();
    }

    private void createOrder(CreateOrderRequest request) {
        var response = api.postForEntity("/orders", request, Void.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private void assertListed(String fullName) {
        var response = api.exchange("/orders", HttpMethod.GET, null,
                new ParameterizedTypeReference<List<OrderResponse>>() {});
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).extracting(OrderResponse::customerFullName).contains(fullName);
    }

    private static CreateOrderRequest order(String fullName, Long productId) {
        return new CreateOrderRequest(fullName, "Moscow", null, "regular", null,
                List.of(new CreateOrderRequest.Item(productId, 1)));
    }

    private record ProductResponse(Long id) {
    }

    private record OrderResponse(String customerFullName) {
    }
}
