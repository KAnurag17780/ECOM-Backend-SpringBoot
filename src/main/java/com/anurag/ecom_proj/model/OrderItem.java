package com.anurag.ecom_proj.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * OrderItem entity — snapshot of a product at the time of order.
 */
@Entity
@Table(name = "order_items")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Product product;

    @Column(nullable = false)
    private int quantity;

    /** Price per unit at the time of order (snapshot). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    /** quantity × unitPrice */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    // Snapshot fields — preserved even if product is later modified
    private String productName;
    private String productBrand;
}
