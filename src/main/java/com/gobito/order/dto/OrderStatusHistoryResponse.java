
package com.gobito.order.dto;

import java.time.LocalDateTime;

import com.gobito.order.entity.OrderStatus;

public class OrderStatusHistoryResponse {

    private OrderStatus status;
    private String changedBy;
    private LocalDateTime changedAt;

    public OrderStatusHistoryResponse(
            OrderStatus status,
            String changedBy,
            LocalDateTime changedAt) {

        this.status = status;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
