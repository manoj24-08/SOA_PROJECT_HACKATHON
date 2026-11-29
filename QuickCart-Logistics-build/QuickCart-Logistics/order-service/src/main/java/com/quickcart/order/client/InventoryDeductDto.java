package com.quickcart.order.client;

/**
 * Payload for requesting inventory deduction via Feign.
 */
public class InventoryDeductDto {

    private Integer quantity;

    public InventoryDeductDto() {
    }

    public InventoryDeductDto(Integer quantity) {
        this.quantity = quantity;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
