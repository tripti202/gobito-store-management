
package com.gobito.order.dto;

import java.time.LocalDate;
import java.util.List;

import com.gobito.order.entity.FulfillmentType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class PlaceOrderRequest {

    @NotNull(message = "Store ID is required")
    @Positive(message = "Store ID must be positive")
    private Long storeId;

    @NotNull(message = "Fulfillment type is required")
    private FulfillmentType fulfillmentType;

    @NotNull(message = "Customer deadline is required")
    @FutureOrPresent(message = "Deadline cannot be in the past")
    private LocalDate customerDeadline;

    @Size(max = 500, message = "Delivery address cannot exceed 500 characters")
    private String deliveryAddress;

    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<OrderItemRequest> items;

    public Long getStoreId() {
        return storeId;
    }

    public void setStoreId(Long storeId) {
        this.storeId = storeId;
    }

    public FulfillmentType getFulfillmentType() {
        return fulfillmentType;
    }

    public void setFulfillmentType(FulfillmentType fulfillmentType) {
        this.fulfillmentType = fulfillmentType;
    }

    public LocalDate getCustomerDeadline() {
        return customerDeadline;
    }

    public void setCustomerDeadline(LocalDate customerDeadline) {
        this.customerDeadline = customerDeadline;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public List<OrderItemRequest> getItems() {
        return items;
    }

    public void setItems(List<OrderItemRequest> items) {
        this.items = items;
    }
}

