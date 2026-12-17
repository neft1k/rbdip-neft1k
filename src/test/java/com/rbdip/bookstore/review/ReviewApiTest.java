package com.rbdip.bookstore.review;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.purchase.PurchaseLookup;
import com.rbdip.bookstore.reference.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

class ReviewApiTest extends AbstractIntegrationTest {

    @Autowired
    private PurchaseLookup purchaseLookup;

    @Test
    void looksUpPurchasesByProductAndCustomerAndPreservesReviewSubmission() {
        Long purchasedProduct = createProduct("Refactoring");
        Long otherProduct = createProduct("Working Effectively with Legacy Code");
        String customerName = "  Anna  Sidorova ";
        var request = Map.of("customerFullName", customerName, "customerAddress", "Moscow",
                "items", List.of(Map.of("productId", purchasedProduct, "quantity", 1)));
        assertThat(restTemplate.postForEntity("/orders", request, Void.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        assertThat(purchaseLookup.hasPurchase(purchasedProduct, customerName)).isTrue();
        assertThat(purchaseLookup.hasPurchase(purchasedProduct, "Other Customer")).isFalse();
        assertThat(purchaseLookup.hasPurchase(otherProduct, customerName)).isFalse();

        String path = "/products/" + otherProduct + "/reviews";
        assertThat(restTemplate.postForEntity(
                path, Map.of("authorName", customerName, "rating", 5, "comment", "Interesting"), Void.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(restTemplate.postForEntity(path, Map.of("rating", 4), Void.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        var response = restTemplate.exchange(path, HttpMethod.GET, null,
                new ParameterizedTypeReference<List<ReviewResponse>>() {});
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactlyInAnyOrder(
                new ReviewResponse(customerName, 5, "Interesting"), new ReviewResponse("anonymous", 4, ""));
    }

    private Long createProduct(String name) {
        var response = restTemplate.postForEntity(
                "/products", Map.of("name", name, "price", "19.99"), CreatedResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().id();
    }

    private record CreatedResponse(Long id) {
    }

    private record ReviewResponse(String authorName, int rating, String comment) {
    }
}
