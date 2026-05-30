package com.saleserp.order.exception;

import com.saleserp.order.entity.OrderStatus;

public class InvalidOrderStatusTransitionException extends RuntimeException {

    public InvalidOrderStatusTransitionException(OrderStatus currentStatus, OrderStatus requestedStatus) {
        super("Cannot move order from " + currentStatus + " to " + requestedStatus);
    }
}
