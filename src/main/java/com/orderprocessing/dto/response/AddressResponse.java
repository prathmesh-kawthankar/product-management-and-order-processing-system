package com.orderprocessing.dto.response;

import java.time.Instant;

public record AddressResponse(
        Long id,
        String fullName,
        String phone,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean defaultAddress,
        Instant createdAt,
        Instant updatedAt
) {
}
