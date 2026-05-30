package com.saleserp.inventory.exception;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(Long productId, String warehouse, Integer availableStock, Integer requestedQuantity) {
        super("Insufficient stock for product " + productId
                + " in warehouse " + warehouse
                + ". Available: " + availableStock
                + ", requested: " + requestedQuantity);
    }
}