package com.saleserp.product.dto;

public record FieldErrorResponse(
        String field,
        String message
) {
}
