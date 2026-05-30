package com.saleserp.order.dto;

public record AuthenticatedUser(
        Long id,
        String email,
        String name,
        String role
) {
}
