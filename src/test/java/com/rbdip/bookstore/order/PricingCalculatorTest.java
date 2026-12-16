package com.rbdip.bookstore.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.rbdip.bookstore.order.PricingCalculator.LineItem;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingCalculatorTest {

    private final PricingCalculator calculator = new PricingCalculator();

    @ParameterizedTest
    @CsvSource(nullValues = "NONE", value = {
        "10.00,  1,  regular,    NONE,           10.00",
        "10.00, 10,  regular,    NONE,          100.00",
        "10.00, 11,  regular,    NONE,          104.50",
        "100.00, 1,  vip,        NONE,           90.00",
        "100.00, 1,  wholesale,  NONE,           85.00",
        "100.00, 1,  unknown,    UNKNOWN,       100.00",
        "100.00, 1,  NONE,       NONE,          100.00",
        "100.00, 1,  regular,    SAVE10,         90.00",
        "100.00, 1,  regular,    SAVE20PERCENT,  80.00",
        "100.05, 1,  vip,        SAVE20PERCENT,  72.04",
        "9.99,   1,  regular,    SAVE10,          0.00",
        "10.00,  1,  regular,    SAVE10,          0.00",
        "10.01,  1,  regular,    SAVE10,          0.01",
        "1000.00, 1, regular,    NONE,         1000.00",
        "1000.01, 1, regular,    NONE,          980.01",
        "1000.01, 1, regular,    SAVE10,        990.01",
        "0.005,  1,  regular,    NONE,            0.01",
        "-5.00,  1,  regular,    NONE,            0.00",
        "5.00,  -1,  regular,    NONE,            0.00",
        "5.00,   0,  regular,    NONE,            0.00"
    })
    void calculatesTotalsAroundDiscountBoundaries(
            String price, int quantity, String customerType, String couponCode, String expected) {
        BigDecimal total = calculator.calculateOrderTotal(List.of(item(price, quantity)), customerType, couponCode);

        assertThat(total).isEqualTo(new BigDecimal(expected));
    }

    @Test
    void appliesLineDiscountBeforeCustomerDiscountAndCoupon() {
        BigDecimal total = calculator.calculateOrderTotal(
                List.of(item("100.00", 11), item("77.00", 1)), "vip", "SAVE10");

        assertThat(total).isEqualTo(new BigDecimal("999.80"));
    }

    @Test
    void returnsZeroForAnEmptyOrder() {
        BigDecimal total = calculator.calculateOrderTotal(List.of(), "regular", null);

        assertThat(total).isEqualTo(new BigDecimal("0.00"));
    }

    private static LineItem item(String price, int quantity) {
        return new LineItem(new BigDecimal(price), quantity);
    }
}
