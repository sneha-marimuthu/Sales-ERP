package com.saleserp.order.exception;

import com.saleserp.order.entity.OrderStatus;

public class InvalidOrderStatusException extends RuntimeException {

    public InvalidOrderStatusException(OrderStatus currentStatus, OrderStatus requestedStatus) {
        super("Cannot move order from " + currentStatus + " to " + requestedStatus);
    }
}
