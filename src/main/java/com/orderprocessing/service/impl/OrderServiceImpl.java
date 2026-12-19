package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.CheckoutRequest;
import com.orderprocessing.dto.response.OrderResponse;
import com.orderprocessing.dto.response.PagedResponse;
import com.orderprocessing.entity.Address;
import com.orderprocessing.entity.Cart;
import com.orderprocessing.entity.CartItem;
import com.orderprocessing.entity.Inventory;
import com.orderprocessing.entity.Order;
import com.orderprocessing.entity.OrderItem;
import com.orderprocessing.entity.Product;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.OrderStatus;
import com.orderprocessing.exception.EmptyCartException;
import com.orderprocessing.exception.InsufficientInventoryException;
import com.orderprocessing.exception.InvalidOperationException;
import com.orderprocessing.exception.ProductUnavailableException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.AddressRepository;
import com.orderprocessing.repository.CartItemRepository;
import com.orderprocessing.repository.CartRepository;
import com.orderprocessing.repository.InventoryRepository;
import com.orderprocessing.repository.OrderRepository;
import com.orderprocessing.repository.UserRepository;
import com.orderprocessing.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final AddressRepository addressRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;
    private final DtoMapper dtoMapper;

    public OrderServiceImpl(OrderRepository orderRepository,
                            CartRepository cartRepository,
                            CartItemRepository cartItemRepository,
                            AddressRepository addressRepository,
                            InventoryRepository inventoryRepository,
                            UserRepository userRepository,
                            DtoMapper dtoMapper) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.addressRepository = addressRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Address shippingAddress = addressRepository.findByIdAndUserId(request.addressId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found with id: " + request.addressId()));

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new EmptyCartException("Cannot checkout with an empty cart"));

        List<CartItem> cartItems = cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());
        if (cartItems.isEmpty()) {
            throw new EmptyCartException("Cannot checkout with an empty cart");
        }

        List<Long> sortedProductIds = cartItems.stream()
                .map(item -> item.getProduct().getId())
                .distinct()
                .sorted()
                .toList();

        // Acquire pessimistic write locks in deterministic product ID order before loading Product/Inventory
        // so Hibernate and InnoDB read the latest committed state and prevent overselling/deadlocks.
        Map<Long, Inventory> lockedInventories = inventoryRepository
                .findAllByProductIdInOrderByProductIdAscForUpdate(sortedProductIds)
                .stream()
                .collect(Collectors.toMap(inv -> inv.getProduct().getId(), Function.identity()));

        BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (CartItem cartItem : cartItems) {
            Long productId = cartItem.getProduct().getId();
            Inventory inventory = lockedInventories.get(productId);
            if (inventory == null) {
                throw new ResourceNotFoundException("Inventory not found for product id: " + productId);
            }

            Product product = inventory.getProduct();
            if (!product.isEnabled()) {
                throw new ProductUnavailableException("Product '" + product.getName() + "' is currently unavailable");
            }

            int requestedQuantity = cartItem.getQuantity();
            if (requestedQuantity <= 0) {
                throw new InvalidOperationException("Cart item quantity must be greater than zero");
            }

            int available = inventory.getAvailableQuantity();
            if (available < requestedQuantity) {
                throw new InsufficientInventoryException(
                        "Insufficient inventory for product '" + product.getName()
                                + "': requested " + requestedQuantity + ", available " + available);
            }

            BigDecimal unitPrice = product.getPrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(requestedQuantity))
                    .setScale(2, RoundingMode.HALF_UP);
            totalAmount = totalAmount.add(lineTotal);
        }

        Order order = new Order(
                generateOrderNumber(),
                user,
                OrderStatus.PLACED,
                totalAmount,
                shippingAddress
        );

        for (CartItem cartItem : cartItems) {
            Inventory inventory = lockedInventories.get(cartItem.getProduct().getId());
            Product product = inventory.getProduct();
            int requestedQuantity = cartItem.getQuantity();

            inventory.setAvailableQuantity(inventory.getAvailableQuantity() - requestedQuantity);

            BigDecimal unitPrice = product.getPrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(requestedQuantity))
                    .setScale(2, RoundingMode.HALF_UP);

            OrderItem orderItem = new OrderItem(
                    product,
                    product.getSku(),
                    product.getName(),
                    unitPrice,
                    requestedQuantity,
                    lineTotal
            );
            order.addItem(orderItem);
        }

        inventoryRepository.saveAll(lockedInventories.values());
        Order savedOrder = orderRepository.save(order);

        cart.clearItems();
        cartRepository.save(cart);

        return dtoMapper.toOrderResponse(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> listMyOrders(Long userId, Pageable pageable) {
        Page<OrderResponse> page = orderRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(dtoMapper::toOrderResponse);
        return PagedResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getMyOrder(Long userId, Long orderId) {
        Order order = orderRepository.findWithDetailsByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        return dtoMapper.toOrderResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> listAllOrders(OrderStatus status, Pageable pageable) {
        Page<Order> page = status != null
                ? orderRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
                : orderRepository.findAllByOrderByCreatedAtDesc(pageable);
        return PagedResponse.from(page.map(dtoMapper::toOrderResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {
        Order order = orderRepository.findWithDetailsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        return dtoMapper.toOrderResponse(order);
    }

    private String generateOrderNumber() {
        return "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
