package com.saleserp.order.mapper;

import com.saleserp.order.dto.OrderItemResponse;
import com.saleserp.order.dto.OrderResponse;
import com.saleserp.order.dto.OrderStatusHistoryResponse;
import com.saleserp.order.entity.OrderItem;
import com.saleserp.order.entity.OrderStatusHistory;
import com.saleserp.order.entity.SalesOrder;
import java.util.Comparator;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public OrderResponse toResponse(SalesOrder order) {
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getPaymentMethod(),
                order.getPaymentStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.getItems()
                        .stream()
                        .sorted(Comparator.comparing(OrderItem::getId, Comparator.nullsLast(Long::compareTo)))
                        .map(this::toResponse)
                        .toList()
        );
    }

    private OrderItemResponse toResponse(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getProductId(),
                item.getQuantity(),
                item.getPrice(),
                item.getSubtotal(),
                item.getWarehouse()
        );
    }

    public OrderStatusHistoryResponse toResponse(OrderStatusHistory history) {
        return new OrderStatusHistoryResponse(
                history.getId(),
                history.getOrder().getId(),
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getChangedBy(),
                history.getChangedAt()
        );
    }
}
