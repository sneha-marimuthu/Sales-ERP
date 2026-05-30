package com.saleserp.inventory.dto;

public record FieldErrorResponse(
        String field,
        String message
) {
}