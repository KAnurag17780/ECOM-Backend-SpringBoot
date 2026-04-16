package com.anurag.ecom_proj.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Product entity — core catalog item.
 * Images are stored on the filesystem; only the path is persisted.
 */
@Entity
@Table(name = "products")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private String brand;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    private LocalDate releaseDate;

    private boolean productAvailable;

    @Column(nullable = false)
    private int stockQuantity;

    // ── Image fields (filesystem storage) ──

    private String imageName;

    private String imageType;

    /** Relative path to the image file on disk (e.g. "uploads/product-images/uuid.jpg") */
    private String imageUrl;

    // ── Category relationship ──

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Category category;
}
