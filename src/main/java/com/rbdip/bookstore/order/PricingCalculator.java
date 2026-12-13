package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PricingCalculator {

    private static final int BULK_QUANTITY_THRESHOLD = 10;
    private static final BigDecimal BULK_PRICE_MULTIPLIER = new BigDecimal("0.95");
    private static final String VIP_CUSTOMER_TYPE = "vip";
    private static final String WHOLESALE_CUSTOMER_TYPE = "wholesale";
    private static final BigDecimal VIP_PRICE_MULTIPLIER = new BigDecimal("0.9");
    private static final BigDecimal WHOLESALE_PRICE_MULTIPLIER = new BigDecimal("0.85");
    private static final String SAVE10_COUPON = "SAVE10";
    private static final String SAVE20_PERCENT_COUPON = "SAVE20PERCENT";
    private static final BigDecimal SAVE10_DISCOUNT = BigDecimal.TEN;
    private static final BigDecimal SAVE20_PRICE_MULTIPLIER = new BigDecimal("0.8");
    private static final BigDecimal HIGH_ORDER_TOTAL_THRESHOLD = new BigDecimal("1000");
    private static final BigDecimal HIGH_ORDER_PRICE_MULTIPLIER = new BigDecimal("0.98");
    private static final int MONEY_SCALE = 2;

    public record LineItem(BigDecimal price, int quantity) {
    }

    public BigDecimal calculateOrderTotal(List<LineItem> items, String customerType, String couponCode) {
        BigDecimal total = BigDecimal.ZERO;

        for (LineItem item : items) {
            BigDecimal linePrice = item.price().multiply(BigDecimal.valueOf(item.quantity()));
            if (item.quantity() > BULK_QUANTITY_THRESHOLD) {
                linePrice = linePrice.multiply(BULK_PRICE_MULTIPLIER);
            }
            total = total.add(linePrice);
        }

        total = applyCustomerDiscount(total, customerType);
        total = applyCoupon(total, couponCode).max(BigDecimal.ZERO);
        if (total.compareTo(HIGH_ORDER_TOTAL_THRESHOLD) > 0) {
            total = total.multiply(HIGH_ORDER_PRICE_MULTIPLIER);
        }

        return total.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal applyCustomerDiscount(BigDecimal total, String customerType) {
        if (VIP_CUSTOMER_TYPE.equals(customerType)) {
            return total.multiply(VIP_PRICE_MULTIPLIER);
        }
        if (WHOLESALE_CUSTOMER_TYPE.equals(customerType)) {
            return total.multiply(WHOLESALE_PRICE_MULTIPLIER);
        }
        return total;
    }

    private static BigDecimal applyCoupon(BigDecimal total, String couponCode) {
        if (SAVE10_COUPON.equals(couponCode)) {
            return total.subtract(SAVE10_DISCOUNT);
        }
        if (SAVE20_PERCENT_COUPON.equals(couponCode)) {
            return total.multiply(SAVE20_PRICE_MULTIPLIER);
        }
        return total;
    }
}
