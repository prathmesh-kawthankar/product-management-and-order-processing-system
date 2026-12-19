package com.orderprocessing.service.impl;

import com.orderprocessing.dto.request.AddCartItemRequest;
import com.orderprocessing.dto.request.UpdateCartItemRequest;
import com.orderprocessing.dto.response.CartResponse;
import com.orderprocessing.entity.Cart;
import com.orderprocessing.entity.CartItem;
import com.orderprocessing.entity.Product;
import com.orderprocessing.entity.User;
import com.orderprocessing.exception.InsufficientInventoryException;
import com.orderprocessing.exception.ProductUnavailableException;
import com.orderprocessing.exception.ResourceNotFoundException;
import com.orderprocessing.mapper.DtoMapper;
import com.orderprocessing.repository.CartItemRepository;
import com.orderprocessing.repository.CartRepository;
import com.orderprocessing.repository.ProductRepository;
import com.orderprocessing.repository.UserRepository;
import com.orderprocessing.service.CartService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartServiceImpl implements CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final DtoMapper dtoMapper;

    public CartServiceImpl(CartRepository cartRepository,
                           CartItemRepository cartItemRepository,
                           ProductRepository productRepository,
                           UserRepository userRepository,
                           DtoMapper dtoMapper) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.dtoMapper = dtoMapper;
    }

    @Override
    @Transactional
    public CartResponse getCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return dtoMapper.toCartResponse(cart);
    }

    @Override
    @Transactional
    public CartResponse addItem(Long userId, AddCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        Product product = productRepository.findWithDetailsById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + request.productId()));

        CartItem existing = cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId()).orElse(null);
        long combinedQuantity = (long) request.quantity() + (existing != null ? existing.getQuantity() : 0L);
        if (combinedQuantity > Integer.MAX_VALUE) {
            throw new InsufficientInventoryException("Requested quantity exceeds maximum allowed inventory limit");
        }
        int targetQuantity = (int) combinedQuantity;

        validateProductAndStock(product, targetQuantity);

        if (existing != null) {
            existing.setQuantity(targetQuantity);
        } else {
            cart.addItem(new CartItem(cart, product, targetQuantity));
        }
        cartRepository.save(cart);
        return dtoMapper.toCartResponse(loadCartWithItems(userId));
    }

    @Override
    @Transactional
    public CartResponse updateItemQuantity(Long userId, Long itemId, UpdateCartItemRequest request) {
        CartItem item = cartItemRepository.findByIdAndCartUserId(itemId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found with id: " + itemId));

        Product product = productRepository.findWithDetailsById(item.getProduct().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        validateProductAndStock(product, request.quantity());
        item.setQuantity(request.quantity());
        cartItemRepository.save(item);
        return dtoMapper.toCartResponse(loadCartWithItems(userId));
    }

    @Override
    @Transactional
    public CartResponse removeItem(Long userId, Long itemId) {
        CartItem item = cartItemRepository.findByIdAndCartUserId(itemId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found with id: " + itemId));
        Cart cart = item.getCart();
        cart.removeItem(item);
        cartRepository.save(cart);
        return dtoMapper.toCartResponse(loadCartWithItems(userId));
    }

    @Override
    @Transactional
    public void clearCart(Long userId) {
        cartRepository.findWithItemsByUserId(userId).ifPresent(cart -> {
            cart.clearItems();
            cartRepository.save(cart);
        });
    }

    private Cart getOrCreateCart(Long userId) {
        return cartRepository.findWithItemsByUserId(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            Cart created = cartRepository.save(new Cart(user));
            return loadCartWithItems(created.getUser().getId());
        });
    }

    private Cart loadCartWithItems(Long userId) {
        return cartRepository.findWithItemsByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));
    }

    private void validateProductAndStock(Product product, int requestedQuantity) {
        if (!product.isEnabled()) {
            throw new ProductUnavailableException("Product '" + product.getName() + "' is currently unavailable");
        }
        int available = product.getInventory() != null ? product.getInventory().getAvailableQuantity() : 0;
        if (available < requestedQuantity) {
            throw new InsufficientInventoryException(
                    "Insufficient inventory for product '" + product.getName()
                            + "': requested " + requestedQuantity + ", available " + available);
        }
    }
}
