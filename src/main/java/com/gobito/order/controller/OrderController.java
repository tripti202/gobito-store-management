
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

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(
            @Valid @RequestBody PlaceOrderRequest request,
            Authentication authentication) {

        OrderResponse response = orderService.placeOrder(
                request,
                authentication.getName());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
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
    
}
