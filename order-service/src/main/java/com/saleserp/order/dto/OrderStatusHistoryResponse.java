package com.saleserp.order.dto;

import com.saleserp.order.entity.OrderStatus;
import java.time.Instant;

public record OrderStatusHistoryResponse(
        Long id,
        Long orderId,
        OrderStatus previousStatus,
        OrderStatus newStatus,
        String changedBy,
        Instant changedAt
) {
}
