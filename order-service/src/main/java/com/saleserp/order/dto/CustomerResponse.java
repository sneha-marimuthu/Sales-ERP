package com.saleserp.order.dto;

public record CustomerResponse(
        Long id,
        String name,
        String email,
        String role
) {
}
