package com.saleserp.order.client;

import java.time.Instant;

public record InventoryResponse(
        Long id,
        Long productId,
        String warehouse,
        Integer quantity,
        Integer reservedQuantity,
        Integer availableQuantity,
        Integer stock,
        Integer reserved,
        Instant createdAt,
        Instant updatedAt
) {
}
