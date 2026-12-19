package com.orderprocessing.dto.response;

public record AuthResponse(
        String tokenType,
        String accessToken,
        long expiresInMs,
        UserResponse user
) {
}
