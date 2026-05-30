package com.salesERP.dto;

import com.salesERP.entity.Role;
import java.time.Instant;

public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        Instant createdAt
) {
}
