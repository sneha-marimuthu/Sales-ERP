package com.saleserp.order.exception;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(Long productId, String warehouse, int available, int requested) {
        super("Insufficient stock for product " + productId
                + " in warehouse " + warehouse
                + ". Available: " + available
                + ", requested: " + requested);
    }
}
