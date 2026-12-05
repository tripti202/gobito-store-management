
package com.gobito.order.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class OrderItemRequest {

    @NotNull(message = "Inventory lot ID is required")
    @Positive(message = "Inventory lot ID must be positive")
    private Long inventoryLotId;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Integer quantity;

    public Long getInventoryLotId() {
        return inventoryLotId;
    }

    public void setInventoryLotId(Long inventoryLotId) {
        this.inventoryLotId = inventoryLotId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
