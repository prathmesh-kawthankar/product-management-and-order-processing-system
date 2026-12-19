package com.orderprocessing.dto.response;

import com.orderprocessing.enums.RoleName;

import java.time.Instant;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        RoleName role,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
