package com.saleserp.order.dto;

public record FieldErrorResponse(
        String field,
        String message
) {
}
