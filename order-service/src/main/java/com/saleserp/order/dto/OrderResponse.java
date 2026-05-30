package com.saleserp.order.dto;

import com.saleserp.order.entity.OrderStatus;
import com.saleserp.order.entity.PaymentMethod;
import com.saleserp.order.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        Long userId,
        BigDecimal totalAmount,
        OrderStatus status,
        PaymentMethod paymentMethod,
        PaymentStatus paymentStatus,
        Instant createdAt,
        Instant updatedAt,
        List<OrderItemResponse> items
) {
}
