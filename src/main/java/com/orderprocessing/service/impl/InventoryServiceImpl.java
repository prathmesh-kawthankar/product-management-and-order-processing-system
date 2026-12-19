package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.UpdateInventoryRequest;
import com.orderprocessing.dto.response.InventoryResponse;
import com.orderprocessing.entity.Inventory;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.InventoryRepository;
import com.orderprocessing.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final DtoMapper dtoMapper;

    public InventoryServiceImpl(InventoryRepository inventoryRepository, DtoMapper dtoMapper) {
        this.inventoryRepository = inventoryRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryResponse getInventory(Long productId) {
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));
        return dtoMapper.toInventoryResponse(inventory);
    }

    @Override
    @Transactional
    public InventoryResponse updateInventory(Long productId, UpdateInventoryRequest request) {
        Inventory inventory = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product id: " + productId));
        inventory.setAvailableQuantity(request.availableQuantity());
        return dtoMapper.toInventoryResponse(inventoryRepository.save(inventory));
    }
}
