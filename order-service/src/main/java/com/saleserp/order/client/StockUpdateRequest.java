package com.saleserp.order.client;

public record StockUpdateRequest(
        Long productId,
        String warehouse,
        Integer quantity,
        String reference
) {
}
