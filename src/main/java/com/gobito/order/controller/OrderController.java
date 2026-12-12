
package com.gobito.order.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gobito.order.dto.OrderResponse;
import com.gobito.order.dto.PlaceOrderRequest;
import com.gobito.order.service.OrderService;
import org.springframework.web.bind.annotation.PatchMapping;
import com.gobito.order.dto.ScheduleOrderRequest;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import com.gobito.order.dto.OrderStatusHistoryResponse;
import org.springframework.web.bind.annotation.RequestHeader;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    
    @GetMapping("/my-orders")
    public ResponseEntity<List<OrderResponse>> getMyOrders(
            Authentication authentication) {

        List<OrderResponse> orders =
                orderService.getMyOrders(authentication.getName());

        return ResponseEntity.ok(orders);
    }
    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long orderId,
            Authentication authentication) {

        OrderResponse response = orderService.getOrderById(
                orderId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
    @GetMapping("/store/{storeId}/incoming")
    public ResponseEntity<List<OrderResponse>> getIncomingOrders(
            @PathVariable Long storeId,
            Authentication authentication) {

        List<OrderResponse> orders = orderService.getIncomingOrders(
                storeId,
                authentication.getName()
        );

        return ResponseEntity.ok(orders);
    }
    @PatchMapping("/store/{storeId}/{orderId}/accept")
    public ResponseEntity<OrderResponse> acceptOrder(
            @PathVariable Long storeId,
            @PathVariable Long orderId,
            Authentication authentication) {

        OrderResponse response = orderService.acceptOrder(
                storeId,
                orderId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
    @PatchMapping("/store/{storeId}/{orderId}/reject")
    public ResponseEntity<OrderResponse> rejectOrder(
            @PathVariable Long storeId,
            @PathVariable Long orderId,
            Authentication authentication) {

        OrderResponse response = orderService.rejectOrder(
                storeId,
                orderId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
    
    @PatchMapping("/store/{storeId}/{orderId}/schedule")
    public ResponseEntity<OrderResponse> scheduleOrder(
            @PathVariable Long storeId,
            @PathVariable Long orderId,
            @Valid @RequestBody ScheduleOrderRequest request,
            Authentication authentication) {

        OrderResponse response = orderService.scheduleOrder(
                storeId,
                orderId,
                authentication.getName(),
                request.getScheduledDate()
        );

        return ResponseEntity.ok(response);
    }
    @PatchMapping("/store/{storeId}/{orderId}/start-fulfillment")
    public ResponseEntity<OrderResponse> startFulfillment(
            @PathVariable Long storeId,
            @PathVariable Long orderId,
            Authentication authentication) {

        OrderResponse response = orderService.startFulfillment(
                storeId,
                orderId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
    @PatchMapping("/store/{storeId}/{orderId}/complete")
    public ResponseEntity<OrderResponse> completeOrder(
            @PathVariable Long storeId,
            @PathVariable Long orderId,
            Authentication authentication) {

        OrderResponse response = orderService.completeOrder(
                storeId,
                orderId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }
    @PatchMapping("/{orderId}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable Long orderId,
            Authentication authentication) {

        OrderResponse response = orderService.cancelOrder(
                orderId,
                authentication.getName()
        );

        return ResponseEntity.ok(response);
    }

@GetMapping("/{orderId}/history")
public ResponseEntity<List<OrderStatusHistoryResponse>> getOrderStatusHistory(
        @PathVariable Long orderId,
        Authentication authentication) {

    List<OrderStatusHistoryResponse> history =
            orderService.getOrderStatusHistory(
                    orderId,
                    authentication.getName()
            );

    return ResponseEntity.ok(history);
}
@PostMapping
public ResponseEntity<OrderResponse> placeOrder(
        @Valid @RequestBody PlaceOrderRequest request,
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        Authentication authentication) {

    OrderResponse response = orderService.placeOrder(
            request,
            authentication.getName(),
            idempotencyKey
    );

    return ResponseEntity.ok(response);
}

}
