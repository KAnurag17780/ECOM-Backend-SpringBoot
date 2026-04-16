package com.anurag.ecom_proj.service;

import com.anurag.ecom_proj.dto.OrderItemResponse;
import com.anurag.ecom_proj.dto.OrderRequest;
import com.anurag.ecom_proj.dto.OrderResponse;
import com.anurag.ecom_proj.dto.PagedResponse;
import com.anurag.ecom_proj.exception.BadRequestException;
import com.anurag.ecom_proj.exception.InsufficientStockException;
import com.anurag.ecom_proj.exception.ResourceNotFoundException;
import com.anurag.ecom_proj.model.*;
import com.anurag.ecom_proj.repo.OrderRepository;
import com.anurag.ecom_proj.repo.ProductRepository;
import com.anurag.ecom_proj.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for order placement and management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CartService cartService;

    /**
     * Place an order from the user's current cart contents.
     * - Validates stock for every item
     * - Deducts stock quantities
     * - Creates the order with snapshot data
     * - Clears the cart
     */
    @Transactional
    public OrderResponse placeOrder(String userEmail, OrderRequest request) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Cart cart = cartService.getCartEntity(userEmail);

        if (cart.getCartItems().isEmpty()) {
            throw new BadRequestException("Cannot place order: cart is empty");
        }

        // Build order items from cart, validate and deduct stock
        List<OrderItem> orderItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getCartItems()) {
            Product product = cartItem.getProduct();

            // Re-validate stock at order time
            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new InsufficientStockException(
                        product.getName(), cartItem.getQuantity(), product.getStockQuantity());
            }

            // Deduct stock
            product.setStockQuantity(product.getStockQuantity() - cartItem.getQuantity());
            if (product.getStockQuantity() == 0) {
                product.setProductAvailable(false);
            }
            productRepository.save(product);

            // Create order item with snapshot data
            BigDecimal itemTotal = product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(cartItem.getQuantity())
                    .unitPrice(product.getPrice())
                    .totalPrice(itemTotal)
                    .productName(product.getName())
                    .productBrand(product.getBrand())
                    .build();
            orderItems.add(orderItem);
            totalAmount = totalAmount.add(itemTotal);
        }

        // Create the order
        Order order = Order.builder()
                .user(user)
                .orderItems(orderItems)
                .totalAmount(totalAmount)
                .status(OrderStatus.PENDING)
                .shippingAddress(request.getShippingAddress())
                .paymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : "COD")
                .build();

        // Link order items back to the order
        orderItems.forEach(item -> item.setOrder(order));

        Order savedOrder = orderRepository.save(order);
        log.info("Order placed: ID={}, User={}, Amount={}", savedOrder.getId(), userEmail, totalAmount);

        // Clear the cart after successful order
        cartService.clearCart(userEmail);

        return mapToResponse(savedOrder);
    }

    /**
     * Get all orders for the current user.
     */
    public PagedResponse<OrderResponse> getUserOrders(String userEmail, int page, int size) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", userEmail));

        Pageable pageable = PageRequest.of(page, size);
        Page<Order> orderPage = orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId(), pageable);

        return buildPagedResponse(orderPage);
    }

    /**
     * Get a specific order by ID (user can only see their own).
     */
    public OrderResponse getOrderById(String userEmail, Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        // Ensure the order belongs to the requesting user
        if (!order.getUser().getEmail().equals(userEmail)) {
            throw new BadRequestException("Order does not belong to you");
        }

        return mapToResponse(order);
    }

    /**
     * Get all orders (admin only).
     */
    public PagedResponse<OrderResponse> getAllOrders(int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Order> orderPage = orderRepository.findAll(pageable);
        return buildPagedResponse(orderPage);
    }

    /**
     * Update order status (admin only).
     */
    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, String status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", "id", orderId));

        try {
            OrderStatus newStatus = OrderStatus.valueOf(status.toUpperCase());
            order.setStatus(newStatus);
            order = orderRepository.save(order);
            log.info("Order {} status updated to: {}", orderId, newStatus);
            return mapToResponse(order);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid order status: " + status +
                    ". Valid values: PENDING, CONFIRMED, SHIPPED, DELIVERED, CANCELLED");
        }
    }

    // ── Helpers ──

    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> items = order.getOrderItems().stream()
                .map(item -> OrderItemResponse.builder()
                        .id(item.getId())
                        .productId(item.getProduct().getId())
                        .productName(item.getProductName())
                        .productBrand(item.getProductBrand())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .totalPrice(item.getTotalPrice())
                        .build())
                .collect(Collectors.toList());

        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUser().getId())
                .userName(order.getUser().getFirstName() + " " + order.getUser().getLastName())
                .items(items)
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus().name())
                .shippingAddress(order.getShippingAddress())
                .paymentMethod(order.getPaymentMethod())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private PagedResponse<OrderResponse> buildPagedResponse(Page<Order> orderPage) {
        var content = orderPage.getContent().stream()
                .map(this::mapToResponse)
                .toList();

        return PagedResponse.<OrderResponse>builder()
                .content(content)
                .page(orderPage.getNumber())
                .size(orderPage.getSize())
                .totalElements(orderPage.getTotalElements())
                .totalPages(orderPage.getTotalPages())
                .last(orderPage.isLast())
                .build();
    }
}
