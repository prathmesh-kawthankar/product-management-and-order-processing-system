package com.orderprocessing.service;

import com.orderprocessing.dto.request.CheckoutRequest;
import com.orderprocessing.dto.response.OrderResponse;
import com.orderprocessing.entity.Address;
import com.orderprocessing.entity.Cart;
import com.orderprocessing.entity.CartItem;
import com.orderprocessing.entity.Category;
import com.orderprocessing.entity.Inventory;
import com.orderprocessing.entity.Order;
import com.orderprocessing.entity.Product;
import com.orderprocessing.entity.Role;
import com.orderprocessing.entity.User;
import com.orderprocessing.enums.OrderStatus;
import com.orderprocessing.enums.RoleName;
import com.orderprocessing.exception.EmptyCartException;
import com.orderprocessing.exception.InsufficientInventoryException;
import com.orderprocessing.exception.ProductUnavailableException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.AddressRepository;
import com.orderprocessing.repository.CartItemRepository;
import com.orderprocessing.repository.CartRepository;
import com.orderprocessing.repository.InventoryRepository;
import com.orderprocessing.repository.OrderRepository;
import com.orderprocessing.repository.UserRepository;
import com.orderprocessing.service.impl.OrderServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private CartRepository cartRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private AddressRepository addressRepository;
    @Mock
    private InventoryRepository inventoryRepository;
    @Mock
    private UserRepository userRepository;

    private OrderServiceImpl orderService;

    private User user;
    private Address address;
    private Cart cart;
    private Category category;

    @BeforeEach
    void setUp() {
        orderService = new OrderServiceImpl(
                orderRepository,
                cartRepository,
                cartItemRepository,
                addressRepository,
                inventoryRepository,
                userRepository,
                new DtoMapper()
        );

        Role role = new Role(RoleName.USER);
        user = new User("Alice Buyer", "alice@example.com", "hashed", role);
        ReflectionTestUtils.setField(user, "id", 1L);

        address = new Address(user, "Alice Buyer", "555-0101", "100 Main St", null,
                "Austin", "TX", "78701", "USA", true);
        ReflectionTestUtils.setField(address, "id", 10L);

        cart = new Cart(user);
        ReflectionTestUtils.setField(cart, "id", 20L);

        category = new Category("Electronics", "Devices");
        ReflectionTestUtils.setField(category, "id", 30L);
    }

    @Test
    void checkoutRejectsEmptyCart() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(addressRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(address));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdOrderByIdAsc(20L)).thenReturn(List.of());

        assertThrows(EmptyCartException.class, () -> orderService.checkout(1L, new CheckoutRequest(10L)));
        verify(orderRepository, never()).save(any());
        verify(inventoryRepository, never()).saveAll(any());
    }

    @Test
    void checkoutRejectsMissingOrUnownedAddress() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(addressRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> orderService.checkout(1L, new CheckoutRequest(999L)));
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutFailsWithoutMutatingInventoryWhenSecondItemHasInsufficientStock() {
        Product p1 = createProduct(101L, "SKU-1", "Keyboard", new BigDecimal("50.00"), true, 10);
        Product p2 = createProduct(102L, "SKU-2", "Mouse", new BigDecimal("25.00"), true, 1);

        CartItem item1 = new CartItem(cart, p1, 2);
        CartItem item2 = new CartItem(cart, p2, 3);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(addressRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(address));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdOrderByIdAsc(20L)).thenReturn(List.of(item1, item2));
        when(inventoryRepository.findAllByProductIdInOrderByProductIdAscForUpdate(anyCollection()))
                .thenReturn(List.of(p1.getInventory(), p2.getInventory()));

        assertThrows(InsufficientInventoryException.class, () -> orderService.checkout(1L, new CheckoutRequest(10L)));

        assertEquals(10, p1.getInventory().getAvailableQuantity());
        assertEquals(1, p2.getInventory().getAvailableQuantity());
        verify(inventoryRepository, never()).saveAll(any());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutRejectsDisabledProduct() {
        Product p1 = createProduct(101L, "SKU-1", "Keyboard", new BigDecimal("50.00"), false, 10);
        CartItem item1 = new CartItem(cart, p1, 1);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(addressRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(address));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdOrderByIdAsc(20L)).thenReturn(List.of(item1));
        when(inventoryRepository.findAllByProductIdInOrderByProductIdAscForUpdate(anyCollection()))
                .thenReturn(List.of(p1.getInventory()));

        assertThrows(ProductUnavailableException.class, () -> orderService.checkout(1L, new CheckoutRequest(10L)));
        assertEquals(10, p1.getInventory().getAvailableQuantity());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void checkoutSucceedsDecrementsStockCreatesOrderAndClearsCart() {
        Product p1 = createProduct(101L, "SKU-1", "Keyboard", new BigDecimal("49.99"), true, 5);
        Product p2 = createProduct(102L, "SKU-2", "Mouse", new BigDecimal("20.00"), true, 4);

        CartItem item1 = new CartItem(cart, p1, 2);
        CartItem item2 = new CartItem(cart, p2, 1);
        cart.addItem(item1);
        cart.addItem(item2);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(addressRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(address));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdOrderByIdAsc(20L)).thenReturn(List.of(item1, item2));
        when(inventoryRepository.findAllByProductIdInOrderByProductIdAscForUpdate(anyCollection()))
                .thenReturn(List.of(p1.getInventory(), p2.getInventory()));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order o = invocation.getArgument(0);
            ReflectionTestUtils.setField(o, "id", 500L);
            return o;
        });

        OrderResponse response = orderService.checkout(1L, new CheckoutRequest(10L));

        assertNotNull(response);
        assertEquals(OrderStatus.PLACED, response.status());
        assertEquals(new BigDecimal("119.98"), response.totalAmount());
        assertEquals(2, response.items().size());
        assertEquals(3, p1.getInventory().getAvailableQuantity());
        assertEquals(3, p2.getInventory().getAvailableQuantity());
        assertTrue(cart.getItems().isEmpty());
        verify(inventoryRepository).saveAll(any());
        verify(orderRepository).save(any(Order.class));
        verify(cartRepository).save(cart);
    }

    private Product createProduct(Long id, String sku, String name, BigDecimal price, boolean enabled, int stock) {
        Product product = new Product(sku, name, "Desc", price, category, enabled);
        ReflectionTestUtils.setField(product, "id", id);
        Inventory inventory = new Inventory(product, stock);
        ReflectionTestUtils.setField(inventory, "id", id + 1000);
        product.attachInventory(inventory);
        return product;
    }
}
