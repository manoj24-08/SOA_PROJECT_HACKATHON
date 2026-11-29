package com.quickcart.product.service;

import com.quickcart.product.dto.ProductCreateRequest;
import com.quickcart.product.dto.ProductResponse;
import com.quickcart.product.dto.ProductUpdateRequest;
import com.quickcart.product.entity.Product;
import com.quickcart.product.exception.InvalidProductDataException;
import com.quickcart.product.exception.ResourceNotFoundException;
import com.quickcart.product.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Business service managing product catalog operations in QuickCart Logistics.
 *
 * ARCHITECTURAL CLARIFICATION:
 * As defined in Review 1 Rubric 1 & 2, this service owns product catalog metadata
 * (id, name, category, price) only. Live stock is authoritatively owned by Inventory Service.
 */
@Service
@Transactional
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Retrieves all products or products filtered by category.
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts(String category) {
        List<Product> products;
        if (StringUtils.hasText(category)) {
            products = productRepository.findByCategoryIgnoreCase(category.trim());
        } else {
            products = productRepository.findAll();
        }
        return products.stream()
                .map(ProductResponse::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves a single product by ID.
     */
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product with ID " + id + " was not found"));
        return ProductResponse.fromEntity(product);
    }

    /**
     * Creates a new product catalog item (Admin only).
     */
    public ProductResponse createProduct(ProductCreateRequest request) {
        if (request == null) {
            throw new InvalidProductDataException("Product creation request cannot be null");
        }
        if (request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidProductDataException("Product price must be greater than zero");
        }

        Product product = Product.builder()
                .name(request.getName().trim())
                .category(request.getCategory().trim())
                .price(request.getPrice())
                .build();

        Product savedProduct = productRepository.save(product);
        log.info("Created new product with ID: {} and name: '{}'", savedProduct.getProductId(), savedProduct.getName());
        return ProductResponse.fromEntity(savedProduct);
    }

    /**
     * Updates an existing product catalog item (Admin only).
     */
    public ProductResponse updateProduct(Long id, ProductUpdateRequest request) {
        if (request == null) {
            throw new InvalidProductDataException("Product update request cannot be null");
        }
        if (request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidProductDataException("Product price must be greater than zero");
        }

        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product with ID " + id + " was not found"));

        product.setName(request.getName().trim());
        product.setCategory(request.getCategory().trim());
        product.setPrice(request.getPrice());

        Product updatedProduct = productRepository.save(product);
        log.info("Updated product with ID: {}", updatedProduct.getProductId());
        return ProductResponse.fromEntity(updatedProduct);
    }

    /**
     * Deletes a product catalog item by ID (Admin only).
     */
    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Product with ID " + id + " was not found");
        }
        productRepository.deleteById(id);
        log.info("Deleted product with ID: {}", id);
    }
}
