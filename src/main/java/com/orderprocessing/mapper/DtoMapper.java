package com.orderprocessing.mapper;

import com.orderprocessing.dto.response.AddressResponse;
import com.orderprocessing.dto.response.CartItemResponse;
import com.orderprocessing.dto.response.CartResponse;
import com.orderprocessing.dto.response.CategoryResponse;
import com.orderprocessing.dto.response.InventoryResponse;
import com.orderprocessing.dto.response.OrderItemResponse;
import com.orderprocessing.dto.response.OrderResponse;
import com.orderprocessing.dto.response.ProductResponse;
import com.orderprocessing.dto.response.UserResponse;
import com.orderprocessing.entity.Address;
import com.orderprocessing.entity.Cart;
import com.orderprocessing.entity.CartItem;
import com.orderprocessing.entity.Category;
import com.orderprocessing.entity.Inventory;
import com.orderprocessing.entity.Order;
import com.orderprocessing.entity.OrderItem;
import com.orderprocessing.entity.Product;
import com.orderprocessing.entity.User;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class DtoMapper {

    public UserResponse toUserResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().getName(),
                user.isEnabled(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    public CategoryResponse toCategoryResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }

    public ProductResponse toProductResponse(Product product) {
        int availableQuantity = product.getInventory() != null ? product.getInventory().getAvailableQuantity() : 0;
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.isEnabled(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                availableQuantity,
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }

    public InventoryResponse toInventoryResponse(Inventory inventory) {
        return new InventoryResponse(
                inventory.getProduct().getId(),
                inventory.getProduct().getSku(),
                inventory.getProduct().getName(),
                inventory.getAvailableQuantity(),
                inventory.getUpdatedAt()
        );
    }

    public CartItemResponse toCartItemResponse(CartItem item) {
        Product product = item.getProduct();
        BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        int available = product.getInventory() != null ? product.getInventory().getAvailableQuantity() : 0;
        return new CartItemResponse(
                item.getId(),
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getPrice(),
                item.getQuantity(),
                lineTotal,
                product.isEnabled(),
                available
        );
    }

    public CartResponse toCartResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cart.getItems().stream()
                .map(this::toCartItemResponse)
                .toList();
        int totalQuantity = itemResponses.stream()
                .mapToInt(CartItemResponse::quantity)
                .sum();
        BigDecimal subtotal = itemResponses.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(cart.getId(), itemResponses, totalQuantity, subtotal);
    }

    public AddressResponse toAddressResponse(Address address) {
        return new AddressResponse(
                address.getId(),
                address.getFullName(),
                address.getPhone(),
                address.getLine1(),
                address.getLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry(),
                address.isDefaultAddress(),
                address.getCreatedAt(),
                address.getUpdatedAt()
        );
    }

    public OrderItemResponse toOrderItemResponse(OrderItem item) {
        return new OrderItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProductSku(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getLineTotal()
        );
    }

    public OrderResponse toOrderResponse(Order order) {
        OrderResponse.ShippingAddressSnapshot shipping = new OrderResponse.ShippingAddressSnapshot(
                order.getShippingFullName(),
                order.getShippingPhone(),
                order.getShippingLine1(),
                order.getShippingLine2(),
                order.getShippingCity(),
                order.getShippingState(),
                order.getShippingPostalCode(),
                order.getShippingCountry()
        );
        List<OrderItemResponse> items = order.getItems().stream()
                .map(this::toOrderItemResponse)
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser().getId(),
                order.getUser().getEmail(),
                order.getStatus(),
                order.getTotalAmount(),
                shipping,
                items,
                order.getCreatedAt()
        );
    }
}
