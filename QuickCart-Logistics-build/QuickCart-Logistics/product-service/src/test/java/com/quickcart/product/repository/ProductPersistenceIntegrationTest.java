package com.quickcart.product.repository;

import com.quickcart.product.entity.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DisplayName("Product Service - JPA Persistence & Catalog Query Verification Tests")
class ProductPersistenceIntegrationTest {

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
    }

    @Test
    @DisplayName("Should persist and retrieve Product with BigDecimal price precision")
    void testSaveAndRetrieveProduct() {
        Product product = Product.builder()
                .name("Organic Hass Avocado")
                .category("Produce")
                .price(new BigDecimal("2.49"))
                .build();

        Product saved = productRepository.save(product);
        assertThat(saved.getProductId()).isNotNull();

        Optional<Product> found = productRepository.findById(saved.getProductId());
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Organic Hass Avocado");
        assertThat(found.get().getCategory()).isEqualTo("Produce");
        assertThat(found.get().getPrice()).isEqualByComparingTo(new BigDecimal("2.49"));
    }

    @Test
    @DisplayName("Should filter products by category query accurately")
    void testFindByCategory() {
        productRepository.save(new Product(null, "Apples", "Produce", new BigDecimal("1.99")));
        productRepository.save(new Product(null, "Bananas", "Produce", new BigDecimal("0.79")));
        productRepository.save(new Product(null, "Whole Milk", "Dairy", new BigDecimal("3.49")));

        List<Product> produceList = productRepository.findByCategoryIgnoreCase("Produce");
        assertThat(produceList).hasSize(2);
        assertThat(produceList).extracting(Product::getName).containsExactlyInAnyOrder("Apples", "Bananas");

        List<Product> dairyList = productRepository.findByCategoryIgnoreCase("Dairy");
        assertThat(dairyList).hasSize(1);
        assertThat(dairyList.get(0).getName()).isEqualTo("Whole Milk");
    }

    @Test
    @DisplayName("Should update and delete Product entity cleanly")
    void testUpdateAndDeleteProduct() {
        Product product = productRepository.save(new Product(null, "Eggs 12ct", "Dairy", new BigDecimal("3.99")));
        Long id = product.getProductId();

        // Update
        product.setPrice(new BigDecimal("4.29"));
        productRepository.save(product);

        Optional<Product> updated = productRepository.findById(id);
        assertThat(updated).isPresent();
        assertThat(updated.get().getPrice()).isEqualByComparingTo(new BigDecimal("4.29"));

        // Delete
        productRepository.deleteById(id);
        assertThat(productRepository.findById(id)).isEmpty();
    }
}
