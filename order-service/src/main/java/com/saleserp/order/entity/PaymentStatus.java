package com.saleserp.order.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum PaymentStatus {
    PENDING,
    PAID;

    @JsonCreator
    public static PaymentStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return PaymentStatus.valueOf(value.trim().toUpperCase());
    }
}
