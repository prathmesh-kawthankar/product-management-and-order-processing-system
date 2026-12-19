package com.orderprocessing.service;

import com.orderprocessing.dto.request.AddCartItemRequest;
import com.orderprocessing.dto.request.UpdateCartItemRequest;
import com.orderprocessing.dto.response.CartResponse;

public interface CartService {

    CartResponse getCart(Long userId);

    CartResponse addItem(Long userId, AddCartItemRequest request);

    CartResponse updateItemQuantity(Long userId, Long itemId, UpdateCartItemRequest request);

    CartResponse removeItem(Long userId, Long itemId);

    void clearCart(Long userId);
}
