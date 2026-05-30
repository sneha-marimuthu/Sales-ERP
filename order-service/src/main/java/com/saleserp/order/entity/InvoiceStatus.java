package com.saleserp.order.entity;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum InvoiceStatus {
    DRAFT,
    ISSUED,
    PAID,
    CANCELLED;

    @JsonCreator
    public static InvoiceStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return InvoiceStatus.valueOf(value.trim().toUpperCase());
    }
}
