package com.saleserp.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StockUpdateRequest(
        @NotNull(message = "Product id is required")
        Long productId,

        String warehouse,

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be positive")
        Integer quantity,

        String reference
) {
}