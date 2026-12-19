package com.orderprocessing.dto.response;

import com.orderprocessing.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        String userEmail,
        OrderStatus status,
        BigDecimal totalAmount,
        ShippingAddressSnapshot shippingAddress,
        List<OrderItemResponse> items,
        Instant createdAt
) {
    public record ShippingAddressSnapshot(
            String fullName,
            String phone,
            String line1,
            String line2,
            String city,
            String state,
            String postalCode,
            String country
    ) {
    }
}
