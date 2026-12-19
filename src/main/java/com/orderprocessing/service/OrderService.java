package com.orderprocessing.service;

import com.orderprocessing.dto.request.CheckoutRequest;
import com.orderprocessing.dto.response.OrderResponse;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.enums.OrderStatus;
import org.springframework.data.domain.Pageable;

public interface OrderService {

    OrderResponse checkout(Long userId, CheckoutRequest request);

    PagedResponse<OrderResponse> listMyOrders(Long userId, Pageable pageable);

    OrderResponse getMyOrder(Long userId, Long orderId);

    PagedResponse<OrderResponse> listAllOrders(OrderStatus status, Pageable pageable);

    OrderResponse getOrderById(Long orderId);
}
