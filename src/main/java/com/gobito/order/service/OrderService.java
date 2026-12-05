
package com.gobito.order.service;

import org.springframework.stereotype.Service;

import com.gobito.order.repository.OrderRepository;
import com.gobito.inventory.repository.InventoryLotRepository;
import com.gobito.store.repository.StoreRepository;
import com.gobito.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.gobito.store.entity.Store;
import com.gobito.store.entity.StoreStatus;
import com.gobito.user.entity.User;
import com.gobito.user.entity.Role;
import com.gobito.inventory.entity.InventoryLot;

import java.time.LocalDate;

import com.gobito.order.entity.FulfillmentType;
import com.gobito.order.dto.PlaceOrderRequest;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import com.gobito.order.dto.OrderItemRequest;
import java.math.BigDecimal;
import java.util.ArrayList;

import com.gobito.order.entity.Order;
import com.gobito.order.entity.OrderItem;
import com.gobito.order.entity.OrderStatus;

import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;

import com.gobito.order.dto.OrderResponse;
import com.gobito.order.dto.OrderItemResponse;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final StoreRepository storeRepository;
    private final UserRepository userRepository;
    
    

    public OrderService(
            OrderRepository orderRepository,
            InventoryLotRepository inventoryLotRepository,
            StoreRepository storeRepository,
            UserRepository userRepository) {

        this.orderRepository = orderRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.storeRepository = storeRepository;
        this.userRepository = userRepository;
    }
    
    private User getCustomer(String email) {

        User customer = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"));

        if (customer.getRole() != Role.CUSTOMER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers can place orders");
        }

        return customer;
    }
    private Store getActiveStore(Long storeId) {

        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Store not found"));

        if (store.getStatus() != StoreStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This store is not currently accepting orders");
        }

        return store;
    }
    private void validateFulfillment(PlaceOrderRequest request) {

        if (request.getCustomerDeadline().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Customer deadline cannot be in the past");
        }

        if (request.getFulfillmentType() == FulfillmentType.PICKUP) {

            if (request.getDeliveryAddress() != null
                    && !request.getDeliveryAddress().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Delivery address is not required for pickup");
            }

        } else if (request.getFulfillmentType() == FulfillmentType.HOME_DELIVERY) {

            if (request.getDeliveryAddress() == null
                    || request.getDeliveryAddress().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Delivery address is required for home delivery");
            }

        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid fulfillment type");
        }
    }
    private InventoryLot validateInventoryLot(
            Long lotId,
            Long storeId) {

        InventoryLot lot = inventoryLotRepository.findById(lotId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Inventory lot not found: " + lotId));

        if (!lot.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Inventory lot is inactive: " + lotId);
        }

        if (!lot.getExpiryDate().isAfter(LocalDate.now())
                && !lot.getExpiryDate().isEqual(LocalDate.now())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Inventory lot has expired: " + lotId);
        }

        if (!lot.getProduct().getStore().getId().equals(storeId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "All items must belong to the selected store");
        }

        if (!lot.getProduct().isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product is inactive: " + lotId);
        }

        return lot;
    }
    private void validateOrderItems(List<OrderItemRequest> items) {

        Set<Long> lotIds = new HashSet<>();

        for (OrderItemRequest item : items) {

            if (item.getInventoryLotId() == null
                    || item.getQuantity() == null
                    || item.getQuantity() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid inventory lot or quantity");
            }

            if (!lotIds.add(item.getInventoryLotId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate inventory lot in order: "
                                + item.getInventoryLotId());
            }
        }
    }
    private BigDecimal reserveStockAndCreateItems(
            Order order,
            List<OrderItemRequest> items) {

        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequest itemRequest : items) {

            Long lotId = itemRequest.getInventoryLotId();
            Integer quantity = itemRequest.getQuantity();

            InventoryLot lot = validateInventoryLot(
                    lotId,
                    order.getStore().getId());

            int updatedRows = inventoryLotRepository.reserveStock(
                    lotId,
                    quantity,
                    LocalDate.now());

            if (updatedRows == 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for inventory lot: " + lotId);
            }

            BigDecimal purchasePrice = lot.getSellingPrice();

            BigDecimal subtotal = purchasePrice.multiply(
                    BigDecimal.valueOf(quantity));

            OrderItem orderItem = new OrderItem();

            orderItem.setInventoryLot(lot);
            orderItem.setQuantity(quantity);
            orderItem.setPurchasePrice(purchasePrice);
            orderItem.setSubtotal(subtotal);

            order.addItem(orderItem);

            total = total.add(subtotal);
        }

        return total;
    }
    @Transactional
    public OrderResponse placeOrder(
            PlaceOrderRequest request,
            String customerEmail) {

        User customer = getCustomer(customerEmail);

        Store store = getActiveStore(request.getStoreId());

        validateFulfillment(request);

        validateOrderItems(request.getItems());

        Order order = new Order();

        order.setCustomer(customer);
        order.setStore(store);
        order.setStatus(OrderStatus.PENDING_STORE_CONFIRMATION);
        order.setFulfillmentType(request.getFulfillmentType());
        order.setCustomerDeadline(request.getCustomerDeadline());

        if (request.getFulfillmentType() == FulfillmentType.HOME_DELIVERY) {
            order.setDeliveryAddress(request.getDeliveryAddress().trim());
        }

        order.setDeliveryFee(BigDecimal.ZERO);

        BigDecimal itemsTotal = reserveStockAndCreateItems(
                order,
                request.getItems());

        order.setTotalAmount(itemsTotal.add(order.getDeliveryFee()));

        Order savedOrder = orderRepository.save(order);

        return mapToOrderResponse(savedOrder);
    }
    private OrderResponse mapToOrderResponse(Order order) {

        OrderResponse response = new OrderResponse();

        response.setOrderId(order.getId());
        response.setStoreId(order.getStore().getId());
        response.setStoreName(order.getStore().getName());
        response.setStatus(order.getStatus());
        response.setFulfillmentType(order.getFulfillmentType());
        response.setCustomerDeadline(order.getCustomerDeadline());
        response.setScheduledDate(order.getScheduledDate());
        response.setDeliveryAddress(order.getDeliveryAddress());
        response.setDeliveryFee(order.getDeliveryFee());
        response.setTotalAmount(order.getTotalAmount());
        response.setCreatedAt(order.getCreatedAt());

        List<OrderItemResponse> itemResponses = new ArrayList<>();

        for (OrderItem item : order.getItems()) {

            OrderItemResponse itemResponse = new OrderItemResponse();

            InventoryLot lot = item.getInventoryLot();

            itemResponse.setInventoryLotId(lot.getId());
            itemResponse.setProductName(lot.getProduct().getName());
            itemResponse.setExpiryDate(lot.getExpiryDate());
            itemResponse.setQuantity(item.getQuantity());
            itemResponse.setPurchasePrice(item.getPurchasePrice());
            itemResponse.setSubtotal(item.getSubtotal());

            itemResponses.add(itemResponse);
        }

        response.setItems(itemResponses);

        return response;
    }
    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(String customerEmail) {

        User customer = getCustomer(customerEmail);

        List<Order> orders =
                orderRepository.findByCustomerIdOrderByCreatedAtDesc(
                        customer.getId());

        List<OrderResponse> responses = new ArrayList<>();

        for (Order order : orders) {
            responses.add(mapToOrderResponse(order));
        }

        return responses;
    }
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(
            Long orderId,
            String customerEmail) {

        User customer = getCustomer(customerEmail);

        Order order = orderRepository.findByIdAndCustomerId(
                orderId,
                customer.getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found"
        ));

        return mapToOrderResponse(order);
    }
    private Store getStoreForOwner(Long storeId, String ownerEmail) {

        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Store not found"));

        if (!store.getOwner().getEmail().equals(ownerEmail)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not own this store");
        }

        return store;
    }
    @Transactional(readOnly = true)
    public List<OrderResponse> getIncomingOrders(
            Long storeId,
            String ownerEmail) {

        getStoreForOwner(storeId, ownerEmail);

        List<Order> orders =
                orderRepository.findByStoreIdAndStatusOrderByCreatedAtDesc(
                        storeId,
                        OrderStatus.PENDING_STORE_CONFIRMATION
                );

        List<OrderResponse> responses = new ArrayList<>();

        for (Order order : orders) {
            responses.add(mapToOrderResponse(order));
        }

        return responses;
    }
    @Transactional
    public OrderResponse acceptOrder(
            Long storeId,
            Long orderId,
            String ownerEmail) {

        getStoreForOwner(storeId, ownerEmail);

        Order order = orderRepository.findByIdAndStoreId(
                orderId,
                storeId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found for this store"
        ));

        if (order.getStatus() != OrderStatus.PENDING_STORE_CONFIRMATION) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only pending orders can be accepted"
            );
        }

        order.setStatus(OrderStatus.CONFIRMED);

        Order savedOrder = orderRepository.save(order);

        return mapToOrderResponse(savedOrder);
    }
}
