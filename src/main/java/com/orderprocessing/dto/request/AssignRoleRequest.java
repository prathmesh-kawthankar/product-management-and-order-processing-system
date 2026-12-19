package com.orderprocessing.dto.request;

import com.orderprocessing.enums.RoleName;
import jakarta.validation.constraints.NotNull;

public record AssignRoleRequest(
        @NotNull(message = "Role is required")
        RoleName role
) {
}
