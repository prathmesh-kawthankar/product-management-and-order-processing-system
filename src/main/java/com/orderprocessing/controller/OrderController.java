package com.orderprocessing.controller;

import com.orderprocessing.dto.request.CheckoutRequest;
import com.orderprocessing.dto.response.OrderResponse;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.security.SecurityUtils;
import com.orderprocessing.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final SecurityUtils securityUtils;

    public OrderController(OrderService orderService, SecurityUtils securityUtils) {
        this.orderService = orderService;
        this.securityUtils = securityUtils;
    }

    @PostMapping("/checkout")
    public ResponseEntity<OrderResponse> checkout(@Valid @RequestBody CheckoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.checkout(securityUtils.getCurrentUserId(), request));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<OrderResponse>> listMyOrders(@PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(orderService.listMyOrders(securityUtils.getCurrentUserId(), pageable));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getMyOrder(@PathVariable("orderId") Long orderId) {
        return ResponseEntity.ok(orderService.getMyOrder(securityUtils.getCurrentUserId(), orderId));
    }
}
