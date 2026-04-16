package com.anurag.ecom_proj.service;

import com.anurag.ecom_proj.dto.CartItemRequest;
import com.anurag.ecom_proj.dto.CartItemResponse;
import com.anurag.ecom_proj.dto.CartResponse;
import com.anurag.ecom_proj.exception.BadRequestException;
import com.anurag.ecom_proj.exception.InsufficientStockException;
import com.anurag.ecom_proj.exception.ResourceNotFoundException;
import com.anurag.ecom_proj.model.Cart;
import com.anurag.ecom_proj.model.CartItem;
import com.anurag.ecom_proj.model.Product;
import com.anurag.ecom_proj.model.User;
import com.anurag.ecom_proj.repo.CartItemRepository;
import com.anurag.ecom_proj.repo.CartRepository;
import com.anurag.ecom_proj.repo.ProductRepository;
import com.anurag.ecom_proj.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.stream.Collectors;

/**
 * Service for shopping cart operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    /**
     * Get the current user's cart.
     */
    public CartResponse getCart(String userEmail) {
        Cart cart = getOrCreateCart(userEmail);
        return mapToResponse(cart);
    }

    /**
     * Add a product to the cart or increase quantity if already present.
     */
    @Transactional
    public CartResponse addToCart(String userEmail, CartItemRequest request) {
        Cart cart = getOrCreateCart(userEmail);
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", request.getProductId()));

        if (!product.isProductAvailable()) {
            throw new BadRequestException("Product '" + product.getName() + "' is not available");
        }

        // Check if product already in cart
        var existingItem = cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId());

        if (existingItem.isPresent()) {
            CartItem item = existingItem.get();
            int newQuantity = item.getQuantity() + request.getQuantity();
            validateStock(product, newQuantity);
            item.setQuantity(newQuantity);
            item.updatePrices();
            cartItemRepository.save(item);
            log.debug("Updated cart item quantity for product: {}", product.getName());
        } else {
            validateStock(product, request.getQuantity());
            CartItem newItem = CartItem.builder()
                    .cart(cart)
                    .product(product)
                    .quantity(request.getQuantity())
                    .unitPrice(product.getPrice())
                    .totalPrice(product.getPrice().multiply(BigDecimal.valueOf(request.getQuantity())))
                    .build();
            cart.getCartItems().add(newItem);
            cartItemRepository.save(newItem);
            log.debug("Added product to cart: {}", product.getName());
        }

        cart.recalculateTotal();
        cartRepository.save(cart);
        return mapToResponse(cart);
    }

    /**
     * Update the quantity of a cart item.
     */
    @Transactional
    public CartResponse updateCartItem(String userEmail, Long itemId, int quantity) {
        if (quantity < 1) {
            throw new BadRequestException("Quantity must be at least 1");
        }

        Cart cart = getOrCreateCart(userEmail);
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("CartItem", "id", itemId));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new BadRequestException("Cart item does not belong to your cart");
        }

        validateStock(item.getProduct(), quantity);
        item.setQuantity(quantity);
        item.updatePrices();
        cartItemRepository.save(item);

        cart.recalculateTotal();
        cartRepository.save(cart);
        return mapToResponse(cart);
    }

    /**
     * Remove an item from the cart.
     */
    @Transactional
    public CartResponse removeFromCart(String userEmail, Long itemId) {
        Cart cart = getOrCreateCart(userEmail);
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("CartItem", "id", itemId));

        if (!item.getCart().getId().equals(cart.getId())) {
            throw new BadRequestException("Cart item does not belong to your cart");
        }

        cart.getCartItems().remove(item);
        cartItemRepository.delete(item);

        cart.recalculateTotal();
        cartRepository.save(cart);
        return mapToResponse(cart);
    }

    /**
     * Clear all items from the cart.
     */
    @Transactional
    public void clearCart(String userEmail) {
        Cart cart = getOrCreateCart(userEmail);
        cart.getCartItems().clear();
        cart.setTotalPrice(BigDecimal.ZERO);
        cartRepository.save(cart);
        log.info("Cleared cart for user: {}", userEmail);
    }

    // ── Internal helper for OrderService ──

    public Cart getCartEntity(String userEmail) {
        return getOrCreateCart(userEmail);
    }

    // ── Helpers ──

    private Cart getOrCreateCart(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        return cartRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    Cart newCart = Cart.builder().user(user).build();
                    return cartRepository.save(newCart);
                });
    }

    private void validateStock(Product product, int requestedQty) {
        if (product.getStockQuantity() < requestedQty) {
            throw new InsufficientStockException(
                    product.getName(), requestedQty, product.getStockQuantity());
        }
    }

    private CartResponse mapToResponse(Cart cart) {
        var items = cart.getCartItems().stream()
                .map(item -> CartItemResponse.builder()
                        .id(item.getId())
                        .productId(item.getProduct().getId())
                        .productName(item.getProduct().getName())
                        .productBrand(item.getProduct().getBrand())
                        .productImageUrl(item.getProduct().getImageUrl())
                        .unitPrice(item.getUnitPrice())
                        .quantity(item.getQuantity())
                        .totalPrice(item.getTotalPrice())
                        .build())
                .collect(Collectors.toList());

        return CartResponse.builder()
                .id(cart.getId())
                .userId(cart.getUser().getId())
                .items(items)
                .totalPrice(cart.getTotalPrice())
                .totalItems(items.size())
                .build();
    }
}
