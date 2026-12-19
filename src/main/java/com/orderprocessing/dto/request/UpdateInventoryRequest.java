package com.orderprocessing.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateInventoryRequest(
        @NotNull(message = "Available quantity is required")
        @PositiveOrZero(message = "Available quantity must be zero or positive")
        Integer availableQuantity
) {
}
