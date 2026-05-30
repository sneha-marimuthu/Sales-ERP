package com.saleserp.order.exception;

public class ProductUnavailableException extends RuntimeException {

    public ProductUnavailableException(Long productId) {
        super("Product is unavailable with id: " + productId);
    }
}
