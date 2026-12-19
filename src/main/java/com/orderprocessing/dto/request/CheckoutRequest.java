package com.orderprocessing.dto.request;

import jakarta.validation.constraints.NotNull;

public record CheckoutRequest(
        @NotNull(message = "Delivery address ID is required")
        Long addressId
) {
}
