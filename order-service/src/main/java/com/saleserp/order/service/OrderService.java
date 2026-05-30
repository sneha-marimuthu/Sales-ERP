package com.saleserp.order.service;

import com.saleserp.order.dto.CreateOrderRequest;
import com.saleserp.order.dto.OrderResponse;
import com.saleserp.order.dto.OrderStatusHistoryResponse;
import com.saleserp.order.entity.OrderStatus;
import java.util.List;

public interface OrderService {

    OrderResponse createOrder(CreateOrderRequest request, String authorizationHeader);

    List<OrderResponse> getAllOrders();

    OrderResponse getOrder(Long orderId);

    List<OrderResponse> getOrdersByUser(Long userId);

    OrderResponse updateStatus(Long orderId, OrderStatus status, String authorizationHeader);

    OrderResponse cancelOrder(Long orderId, String authorizationHeader);

    List<OrderStatusHistoryResponse> getOrderHistory(Long orderId);
}
