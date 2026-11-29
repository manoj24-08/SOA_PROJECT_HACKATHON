package com.quickcart.order.client;

import java.math.BigDecimal;

/**
 * Product metadata DTO retrieved from Product Service via Feign.
 */
public class ProductDto {

    private Long productId;
    private String name;
    private String category;
    private BigDecimal price;

    public ProductDto() {
    }

    public ProductDto(Long productId, String name, String category, BigDecimal price) {
        this.productId = productId;
        this.name = name;
        this.category = category;
        this.price = price;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public static class Builder {
        private Long productId;
        private String name;
        private String category;
        private BigDecimal price;

        public Builder productId(Long productId) {
            this.productId = productId;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder category(String category) {
            this.category = category;
            return this;
        }

        public Builder price(BigDecimal price) {
            this.price = price;
            return this;
        }

        public ProductDto build() {
            return new ProductDto(productId, name, category, price);
        }
    }
}
