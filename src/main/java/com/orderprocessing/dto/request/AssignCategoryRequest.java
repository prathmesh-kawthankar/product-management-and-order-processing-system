package com.orderprocessing.dto.request;

import jakarta.validation.constraints.NotNull;

public record AssignCategoryRequest(
        @NotNull(message = "Category ID is required")
        Long categoryId
) {
}
