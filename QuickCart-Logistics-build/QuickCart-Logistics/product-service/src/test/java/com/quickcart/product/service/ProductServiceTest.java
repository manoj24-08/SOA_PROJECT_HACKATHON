package com.quickcart.product.service;

import com.quickcart.product.dto.ProductCreateRequest;
import com.quickcart.product.dto.ProductResponse;
import com.quickcart.product.dto.ProductUpdateRequest;
import com.quickcart.product.entity.Product;
import com.quickcart.product.exception.InvalidProductDataException;
import com.quickcart.product.exception.ResourceNotFoundException;
import com.quickcart.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Product Service - Service Layer Unit Tests")
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    private Product organicApples;
    private Product wholeMilk;

    @BeforeEach
    void setUp() {
        organicApples = new Product(1L, "Organic Apples", "Produce", new BigDecimal("4.99"));
        wholeMilk = new Product(2L, "Whole Milk 1 Gallon", "Dairy", new BigDecimal("3.49"));
    }

    @Test
    @DisplayName("Should successfully create a new product")
    void testCreateProductSuccess() {
        ProductCreateRequest request = new ProductCreateRequest("Organic Bananas", "Produce", new BigDecimal("1.99"));
        Product savedProduct = new Product(3L, "Organic Bananas", "Produce", new BigDecimal("1.99"));

        when(productRepository.save(any(Product.class))).thenReturn(savedProduct);

        ProductResponse response = productService.createProduct(request);

        assertNotNull(response);
        assertEquals(3L, response.getProductId());
        assertEquals("Organic Bananas", response.getName());
        assertEquals("Produce", response.getCategory());
        assertEquals(new BigDecimal("1.99"), response.getPrice());
        verify(productRepository, times(1)).save(any(Product.class));
    }

    @Test
    @DisplayName("Should retrieve product by ID successfully")
    void testGetProductByIdSuccess() {
        when(productRepository.findById(1L)).thenReturn(Optional.of(organicApples));

        ProductResponse response = productService.getProductById(1L);

        assertNotNull(response);
        assertEquals(1L, response.getProductId());
        assertEquals("Organic Apples", response.getName());
        assertEquals("Produce", response.getCategory());
        assertEquals(new BigDecimal("4.99"), response.getPrice());
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when product ID is not found")
    void testGetProductByIdNotFound() {
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.getProductById(999L));
    }

    @Test
    @DisplayName("Should retrieve all products")
    void testGetAllProductsWithoutFilter() {
        when(productRepository.findAll()).thenReturn(Arrays.asList(organicApples, wholeMilk));

        List<ProductResponse> responses = productService.getAllProducts(null);

        assertEquals(2, responses.size());
        assertEquals("Organic Apples", responses.get(0).getName());
        assertEquals("Whole Milk 1 Gallon", responses.get(1).getName());
    }

    @Test
    @DisplayName("Should retrieve products filtered by category")
    void testGetAllProductsWithCategoryFilter() {
        when(productRepository.findByCategoryIgnoreCase("Produce")).thenReturn(List.of(organicApples));

        List<ProductResponse> responses = productService.getAllProducts("Produce");

        assertEquals(1, responses.size());
        assertEquals("Produce", responses.get(0).getCategory());
        assertEquals("Organic Apples", responses.get(0).getName());
    }

    @Test
    @DisplayName("Should successfully update an existing product")
    void testUpdateProductSuccess() {
        ProductUpdateRequest updateRequest = new ProductUpdateRequest("Organic Honeycrisp Apples", "Produce", new BigDecimal("5.99"));
        when(productRepository.findById(1L)).thenReturn(Optional.of(organicApples));
        when(productRepository.save(any(Product.class))).thenReturn(organicApples);

        ProductResponse response = productService.updateProduct(1L, updateRequest);

        assertNotNull(response);
        assertEquals("Organic Honeycrisp Apples", response.getName());
        assertEquals(new BigDecimal("5.99"), response.getPrice());
        verify(productRepository, times(1)).save(organicApples);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when updating non-existent product")
    void testUpdateProductNotFound() {
        ProductUpdateRequest updateRequest = new ProductUpdateRequest("Updated Name", "Produce", new BigDecimal("2.99"));
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.updateProduct(999L, updateRequest));
    }

    @Test
    @DisplayName("Should throw InvalidProductDataException when creating product with invalid price")
    void testCreateProductInvalidPrice() {
        ProductCreateRequest zeroPriceRequest = new ProductCreateRequest("Free Samples", "Snacks", BigDecimal.ZERO);
        assertThrows(InvalidProductDataException.class, () -> productService.createProduct(zeroPriceRequest));

        ProductCreateRequest negativePriceRequest = new ProductCreateRequest("Negative Price", "Snacks", new BigDecimal("-1.00"));
        assertThrows(InvalidProductDataException.class, () -> productService.createProduct(negativePriceRequest));
    }

    @Test
    @DisplayName("Should throw InvalidProductDataException when updating product with invalid price")
    void testUpdateProductInvalidPrice() {
        ProductUpdateRequest invalidPriceRequest = new ProductUpdateRequest("Updated", "Snacks", new BigDecimal("-2.50"));
        assertThrows(InvalidProductDataException.class, () -> productService.updateProduct(1L, invalidPriceRequest));
    }

    @Test
    @DisplayName("Should successfully delete an existing product")
    void testDeleteProductSuccess() {
        when(productRepository.existsById(1L)).thenReturn(true);
        doNothing().when(productRepository).deleteById(1L);

        assertDoesNotThrow(() -> productService.deleteProduct(1L));
        verify(productRepository, times(1)).deleteById(1L);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when deleting non-existent product")
    void testDeleteProductNotFound() {
        when(productRepository.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> productService.deleteProduct(999L));
        verify(productRepository, never()).deleteById(999L);
    }
}
