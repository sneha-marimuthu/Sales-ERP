package com.saleserp.order.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum PaymentMethod {
    CASH_ON_DELIVERY,
    UPI;

    @JsonCreator
    public static PaymentMethod fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return PaymentMethod.valueOf(value.trim().toUpperCase());
    }
}
