package com.orderprocessing.service;

import com.orderprocessing.dto.request.UpdateInventoryRequest;
import com.orderprocessing.dto.response.InventoryResponse;

public interface InventoryService {

    InventoryResponse getInventory(Long productId);

    InventoryResponse updateInventory(Long productId, UpdateInventoryRequest request);
}
