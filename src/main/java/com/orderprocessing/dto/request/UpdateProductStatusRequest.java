package com.orderprocessing.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateProductStatusRequest(
        @NotNull(message = "Enabled status is required")
        Boolean enabled
) {
}
