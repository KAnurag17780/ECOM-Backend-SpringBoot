package com.anurag.ecom_proj.service;

import com.anurag.ecom_proj.dto.PagedResponse;
import com.anurag.ecom_proj.dto.ProductRequest;
import com.anurag.ecom_proj.dto.ProductResponse;
import com.anurag.ecom_proj.exception.ResourceNotFoundException;
import com.anurag.ecom_proj.model.Category;
import com.anurag.ecom_proj.model.Product;
import com.anurag.ecom_proj.repo.CategoryRepository;
import com.anurag.ecom_proj.repo.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Service for product CRUD with pagination, search, and image management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final FileStorageService fileStorageService;

    /**
     * Get all products with pagination and sorting.
     */
    public PagedResponse<ProductResponse> getAllProducts(int page, int size, String sortBy, String sortDir) {
        Sort sort = sortDir.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page, size, sort);
        Page<Product> productPage = productRepository.findAll(pageable);

        return buildPagedResponse(productPage);
    }

    /**
     * Get a single product by ID.
     */
    public ProductResponse getProductById(Long id) {
        Product product = findProductOrThrow(id);
        return mapToResponse(product);
    }

    /**
     * Get products by category with pagination.
     */
    public PagedResponse<ProductResponse> getProductsByCategory(Long categoryId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("name").ascending());
        Page<Product> productPage = productRepository.findByCategoryId(categoryId, pageable);
        return buildPagedResponse(productPage);
    }

    /**
     * Search products by keyword with pagination.
     */
    public PagedResponse<ProductResponse> searchProducts(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Product> productPage = productRepository.searchProducts(keyword, pageable);
        return buildPagedResponse(productPage);
    }

    /**
     * Create a new product (admin only).
     */
    @Transactional
    public ProductResponse addProduct(ProductRequest request, MultipartFile imageFile) {
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", request.getCategoryId()));

        Product product = Product.builder()
                .name(request.getName())
                .description(request.getDescription())
                .brand(request.getBrand())
                .price(request.getPrice())
                .releaseDate(request.getReleaseDate())
                .productAvailable(request.isProductAvailable())
                .stockQuantity(request.getStockQuantity())
                .category(category)
                .build();

        // Handle image upload
        if (imageFile != null && !imageFile.isEmpty()) {
            String imageUrl = fileStorageService.storeFile(imageFile);
            product.setImageName(imageFile.getOriginalFilename());
            product.setImageType(imageFile.getContentType());
            product.setImageUrl(imageUrl);
        }

        product = productRepository.save(product);
        log.info("Created product: {} (ID: {})", product.getName(), product.getId());
        return mapToResponse(product);
    }

    /**
     * Update an existing product (admin only).
     */
    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest request, MultipartFile imageFile) {
        Product product = findProductOrThrow(id);

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category", "id", request.getCategoryId()));

        product.setName(request.getName());
        product.setDescription(request.getDescription());
        product.setBrand(request.getBrand());
        product.setPrice(request.getPrice());
        product.setReleaseDate(request.getReleaseDate());
        product.setProductAvailable(request.isProductAvailable());
        product.setStockQuantity(request.getStockQuantity());
        product.setCategory(category);

        // Handle image replacement
        if (imageFile != null && !imageFile.isEmpty()) {
            // Delete old image
            fileStorageService.deleteFile(product.getImageUrl());
            // Store new image
            String imageUrl = fileStorageService.storeFile(imageFile);
            product.setImageName(imageFile.getOriginalFilename());
            product.setImageType(imageFile.getContentType());
            product.setImageUrl(imageUrl);
        }

        product = productRepository.save(product);
        log.info("Updated product: {} (ID: {})", product.getName(), product.getId());
        return mapToResponse(product);
    }

    /**
     * Delete a product (admin only).
     */
    @Transactional
    public void deleteProduct(Long id) {
        Product product = findProductOrThrow(id);
        // Delete associated image
        fileStorageService.deleteFile(product.getImageUrl());
        productRepository.delete(product);
        log.info("Deleted product: {} (ID: {})", product.getName(), product.getId());
    }

    // ── Helpers ──

    private Product findProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", id));
    }

    private ProductResponse mapToResponse(Product product) {
        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .brand(product.getBrand())
                .price(product.getPrice())
                .releaseDate(product.getReleaseDate())
                .productAvailable(product.isProductAvailable())
                .stockQuantity(product.getStockQuantity())
                .imageName(product.getImageName())
                .imageUrl(product.getImageUrl())
                .categoryId(product.getCategory() != null ? product.getCategory().getId() : null)
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .build();
    }

    private PagedResponse<ProductResponse> buildPagedResponse(Page<Product> productPage) {
        var content = productPage.getContent().stream()
                .map(this::mapToResponse)
                .toList();

        return PagedResponse.<ProductResponse>builder()
                .content(content)
                .page(productPage.getNumber())
                .size(productPage.getSize())
                .totalElements(productPage.getTotalElements())
                .totalPages(productPage.getTotalPages())
                .last(productPage.isLast())
                .build();
    }
}
