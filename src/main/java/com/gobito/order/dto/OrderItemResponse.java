
package com.gobito.order.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class OrderItemResponse {

    private Long inventoryLotId;
    private String productName;
    private LocalDate expiryDate;
    private Integer quantity;
    private BigDecimal purchasePrice;
    private BigDecimal subtotal;

    public Long getInventoryLotId() {
        return inventoryLotId;
    }

    public void setInventoryLotId(Long inventoryLotId) {
        this.inventoryLotId = inventoryLotId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getPurchasePrice() {
        return purchasePrice;
    }

    public void setPurchasePrice(BigDecimal purchasePrice) {
        this.purchasePrice = purchasePrice;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = subtotal;
    }
}
