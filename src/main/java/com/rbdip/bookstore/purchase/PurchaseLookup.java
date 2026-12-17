package com.rbdip.bookstore.purchase;

public interface PurchaseLookup {

    boolean hasPurchase(Long productId, String customerName);
}
