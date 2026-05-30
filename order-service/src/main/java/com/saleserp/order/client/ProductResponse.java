package com.saleserp.order.client;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        String name,
        String sku,
        String description,
        String category,
        BigDecimal price,
        Integer stockQuantity,
        BigDecimal gstPercent,
        Instant createdAt,
        Instant updatedAt
) {
}
