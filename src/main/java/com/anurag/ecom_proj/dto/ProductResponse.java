package com.anurag.ecom_proj.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductResponse {
    private Long id;
    private String name;
    private String description;
    private String brand;
    private BigDecimal price;
    private LocalDate releaseDate;
    private boolean productAvailable;
    private int stockQuantity;
    private String imageName;
    private String imageUrl;
    private Long categoryId;
    private String categoryName;
}
