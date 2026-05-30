package com.saleserp.inventory.dto;

import com.saleserp.inventory.entity.TransactionType;
import java.time.Instant;

public record InventoryTransactionResponse(
        Long id,
        Long productId,
        String warehouse,
        TransactionType type,
        Integer quantity,
        String reference,
        Instant createdAt
) {
}