package com.orderprocessing.dto.response;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        boolean enabled,
        Long categoryId,
        String categoryName,
        int availableQuantity,
        Instant createdAt,
        Instant updatedAt
) {
}
