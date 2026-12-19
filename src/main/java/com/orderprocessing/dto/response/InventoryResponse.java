package com.orderprocessing.dto.response;

import java.time.Instant;

public record InventoryResponse(
        Long productId,
        String productSku,
        String productName,
        int availableQuantity,
        Instant updatedAt
) {
}
