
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
import com.gobito.order.repository.IdempotencyRecordRepository;

import java.time.LocalDate;

import com.gobito.order.entity.FulfillmentType;
import com.gobito.order.dto.PlaceOrderRequest;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import com.gobito.order.dto.OrderItemRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Comparator;
import java.util.stream.Collectors;

import com.gobito.order.entity.Order;
import com.gobito.order.entity.OrderItem;
import com.gobito.order.entity.OrderStatus;

import com.gobito.order.repository.OrderStatusHistoryRepository;
import com.gobito.order.entity.OrderStatusHistory;

import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.gobito.order.entity.IdempotencyRecord;

import com.gobito.order.dto.OrderResponse;
import com.gobito.order.dto.OrderItemResponse;

import java.util.List;
import com.gobito.order.dto.OrderStatusHistoryResponse;
import com.gobito.order.entity.OrderStatusHistory;



@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final InventoryLotRepository inventoryLotRepository;
    private final StoreRepository storeRepository;
    private final UserRepository userRepository;
    private final OrderStatusHistoryRepository orderStatusHistoryRepository;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    
    

    public OrderService(
            OrderRepository orderRepository,
            InventoryLotRepository inventoryLotRepository,
            StoreRepository storeRepository,
            UserRepository userRepository,
            OrderStatusHistoryRepository orderStatusHistoryRepository,
            IdempotencyRecordRepository idempotencyRecordRepository) {

        this.orderRepository = orderRepository;
        this.inventoryLotRepository = inventoryLotRepository;
        this.storeRepository = storeRepository;
        this.userRepository = userRepository;
        this.orderStatusHistoryRepository= orderStatusHistoryRepository;
        this.idempotencyRecordRepository = idempotencyRecordRepository;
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
            String customerEmail,
            String idempotencyKey) {

        // 1. Validate idempotency key
        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Idempotency-Key"
            );
        }

        // 2. Identify customer from JWT
        User customer = userRepository.findByEmailForUpdate(customerEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));

        if (customer.getRole() != Role.CUSTOMER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers can place orders"
            );
        }

        // 3. Check whether this request was already processed
        String requestHash = generateRequestHash(request);
        var existingRecord =
                idempotencyRecordRepository
                        .findByIdempotencyKeyAndCustomerId(
                                idempotencyKey,
                                customer.getId()
                        );

        if (existingRecord.isPresent()) {

            IdempotencyRecord record = existingRecord.get();

            if (record.getRequestHash() == null
                    || !record.getRequestHash().equals(requestHash)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key already used with a different request"
                );
            }

            return mapToOrderResponse(record.getOrder());
        }

        // 4. Validate store
        Store store = getActiveStore(request.getStoreId());

        // 5. Validate fulfillment details
        validateFulfillment(request);

        // 6. Validate order items
        validateOrderItems(request.getItems());

        // 7. Create order
        Order order = new Order();

        order.setCustomer(customer);
        order.setStore(store);
        order.setStatus(OrderStatus.PENDING_STORE_CONFIRMATION);
        order.setFulfillmentType(request.getFulfillmentType());
        order.setCustomerDeadline(request.getCustomerDeadline());
        order.setDeliveryAddress(request.getDeliveryAddress());
        order.setDeliveryFee(BigDecimal.ZERO);

        // 8. Reserve stock and create order items
        BigDecimal itemsTotal =
                reserveStockAndCreateItems(order, request.getItems());

        // 9. Calculate final amount
        BigDecimal totalAmount =
                itemsTotal.add(order.getDeliveryFee());

        order.setTotalAmount(totalAmount);

        // 10. Save order first
        Order savedOrder = orderRepository.save(order);

        // 11. Record initial status history
        recordStatusChange(
                savedOrder,
                OrderStatus.PENDING_STORE_CONFIRMATION,
                customerEmail
        );

        // 12. Save idempotency record
        
        IdempotencyRecord record = new IdempotencyRecord();

        record.setIdempotencyKey(idempotencyKey);
        record.setCustomer(customer);
        record.setRequestHash(requestHash);
        record.setOrder(savedOrder);

        idempotencyRecordRepository.save(record);

        // 13. Return response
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

        // 1. Verify store ownership
        getStoreForOwner(storeId, ownerEmail);

        // 2. Find order
        Order order = orderRepository.findByIdAndStoreId(
                orderId,
                storeId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found for this store"
        ));

        // 3. Atomically update status
        int updatedRows = orderRepository.updateStatusIfCurrent(
                orderId,
                storeId,
                OrderStatus.PENDING_STORE_CONFIRMATION,
                OrderStatus.CONFIRMED
        );

        // 4. Check whether this request won
        if (updatedRows == 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order has already been processed"
            );
        }

        // 5. Record history
        recordStatusChange(
                order,
                OrderStatus.CONFIRMED,
                ownerEmail
        );

       
        return getOrderByIdForStore(orderId, storeId);
    }
    @Transactional
    public OrderResponse rejectOrder(
            Long storeId,
            Long orderId,
            String ownerEmail) {

        // 1. Verify store ownership
        getStoreForOwner(storeId, ownerEmail);

        // 2. Find order
        Order order = orderRepository.findByIdAndStoreId(
                orderId,
                storeId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found for this store"
        ));

        // 3. Atomically change PENDING to REJECTED
        int updatedRows = orderRepository.updateStatusIfCurrent(
                orderId,
                storeId,
                OrderStatus.PENDING_STORE_CONFIRMATION,
                OrderStatus.REJECTED
        );

        if (updatedRows == 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order has already been processed"
            );
        }

        // 4. Release reserved inventory
        for (OrderItem item : order.getItems()) {

            int releasedRows = inventoryLotRepository.releaseStock(
                    item.getInventoryLot().getId(),
                    item.getQuantity()
            );

            if (releasedRows == 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Unable to release reserved inventory"
                );
            }
        }

        // 5. Record history
        recordStatusChange(
                order,
                OrderStatus.REJECTED,
                ownerEmail
        );

        return getOrderByIdForStore(orderId, storeId);
    }   
    @Transactional
    public OrderResponse scheduleOrder(
            Long storeId,
            Long orderId,
            String ownerEmail,
            LocalDate scheduledDate) {

        // 1. Verify store ownership
        getStoreForOwner(storeId, ownerEmail);

        // 2. Find order
        Order order = orderRepository.findByIdAndStoreId(
                orderId,
                storeId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found for this store"
        ));

        // 3. Only confirmed orders can be scheduled
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only confirmed orders can be scheduled"
            );
        }

        // 4. Validate scheduled date
        if (scheduledDate == null ||
                scheduledDate.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Scheduled date cannot be in the past"
            );
        }

        // 5. Check customer deadline
        if (scheduledDate.isAfter(order.getCustomerDeadline())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Scheduled date cannot exceed customer deadline"
            );
        }

        // 6. Check inventory expiry dates
        for (OrderItem item : order.getItems()) {

            LocalDate expiryDate = item.getInventoryLot().getExpiryDate();

            if (scheduledDate.isAfter(expiryDate)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Scheduled date cannot exceed inventory expiry date"
                );
            }
        }

        // 7. Update order
        order.setScheduledDate(scheduledDate);
        order.setStatus(OrderStatus.SCHEDULED);
        recordStatusChange(
        	    order,
        	    OrderStatus.SCHEDULED,
        	    ownerEmail
        	);

        Order savedOrder = orderRepository.save(order);

        return mapToOrderResponse(savedOrder);
    }
    @Transactional
    public OrderResponse startFulfillment(
            Long storeId,
            Long orderId,
            String ownerEmail) {

        // 1. Verify store ownership
        getStoreForOwner(storeId, ownerEmail);

        // 2. Find order
        Order order = orderRepository.findByIdAndStoreId(
                orderId,
                storeId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found for this store"
        ));

        // 3. Only scheduled orders can move forward
        if (order.getStatus() != OrderStatus.SCHEDULED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only scheduled orders can start fulfillment"
            );
        }

        // 4. Update status based on fulfillment type
        if (order.getFulfillmentType() == FulfillmentType.PICKUP) {

            order.setStatus(OrderStatus.READY_FOR_PICKUP);

        } else if (order.getFulfillmentType() == FulfillmentType.HOME_DELIVERY) {

            order.setStatus(OrderStatus.OUT_FOR_DELIVERY);

        }

        recordStatusChange(
        	    order,
        	    order.getStatus(),
        	    ownerEmail
        	);
        Order savedOrder = orderRepository.save(order);

        return mapToOrderResponse(savedOrder);
    }

@Transactional
public OrderResponse completeOrder(
        Long storeId,
        Long orderId,
        String ownerEmail) {

    // 1. Verify store ownership
    getStoreForOwner(storeId, ownerEmail);

    // 2. Find order
    Order order = orderRepository.findByIdAndStoreId(
            orderId,
            storeId
    ).orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Order not found for this store"
    ));

    // 3. Validate current status
    boolean canComplete =
            (order.getFulfillmentType() == FulfillmentType.PICKUP
                    && order.getStatus() == OrderStatus.READY_FOR_PICKUP)
            ||
            (order.getFulfillmentType() == FulfillmentType.HOME_DELIVERY
                    && order.getStatus() == OrderStatus.OUT_FOR_DELIVERY);

    if (!canComplete) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Order is not ready to be completed"
        );
    }

    // 4. Consume reserved inventory
    for (OrderItem item : order.getItems()) {

        int updatedRows = inventoryLotRepository.consumeReservedStock(
                item.getInventoryLot().getId(),
                item.getQuantity()
        );

        if (updatedRows == 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Unable to consume reserved inventory for lot "
                            + item.getInventoryLot().getId()
            );
        }
    }

    // 5. Update order status
    order.setStatus(OrderStatus.DELIVERED);

    // 6. Record status history
    recordStatusChange(
            order,
            OrderStatus.DELIVERED,
            ownerEmail
    );

    // 7. Save order
    Order savedOrder = orderRepository.save(order);

    return mapToOrderResponse(savedOrder);
}

    
    @Transactional
    public OrderResponse cancelOrder(
            Long orderId,
            String customerEmail) {

        // 1. Verify customer
        User customer = getCustomer(customerEmail);

        // 2. Find customer's order
        Order order = orderRepository.findByIdAndCustomerId(
                orderId,
                customer.getId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Order not found"
        ));

        // 3. Allow cancellation only for pending or confirmed orders
        if (order.getStatus() != OrderStatus.PENDING_STORE_CONFIRMATION
                && order.getStatus() != OrderStatus.CONFIRMED) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This order cannot be cancelled"
            );
        }

        // 4. Release reserved stock
        for (OrderItem item : order.getItems()) {

            int updatedRows = inventoryLotRepository.releaseStock(
                    item.getInventoryLot().getId(),
                    item.getQuantity()
            );

            if (updatedRows == 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Could not release stock for inventory lot: "
                                + item.getInventoryLot().getId()
                );
            }
        }

        // 5. Update order status
        order.setStatus(OrderStatus.CANCELLED);
        recordStatusChange(
        	    order,
        	    OrderStatus.CANCELLED,
        	    customerEmail
        	);

        Order savedOrder = orderRepository.save(order);

        return mapToOrderResponse(savedOrder);
    }

private void recordStatusChange(Order order, OrderStatus status, String changedBy) {

    OrderStatusHistory history = new OrderStatusHistory();

    history.setOrder(order);
    history.setStatus(status);
    history.setChangedBy(changedBy);

    orderStatusHistoryRepository.save(history);
}

@Transactional(readOnly = true)
public List<OrderStatusHistoryResponse> getOrderStatusHistory(
        Long orderId,
        String customerEmail) {

    // Verify customer
    User customer = getCustomer(customerEmail);

    // Verify order belongs to this customer
    Order order = orderRepository
            .findByIdAndCustomerId(orderId, customer.getId())
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found"
            ));

    // Fetch history in chronological order
    List<OrderStatusHistory> historyList =
            orderStatusHistoryRepository
                    .findByOrderIdOrderByChangedAtAsc(order.getId());

    // Convert entity to DTO
    return historyList.stream()
            .map(history -> new OrderStatusHistoryResponse(
                    history.getStatus(),
                    history.getChangedBy(),
                    history.getChangedAt()
            ))
            .toList();
}
private OrderResponse getOrderByIdForStore(
        Long orderId,
        Long storeId) {

    Order updatedOrder = orderRepository.findByIdAndStoreId(
            orderId,
            storeId
    ).orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Order not found for this store"
    ));

    return mapToOrderResponse(updatedOrder);
}
private String generateRequestHash(PlaceOrderRequest request) {

    String itemsData = request.getItems()
            .stream()
            .sorted(Comparator.comparing(
                    OrderItemRequest::getInventoryLotId
            ))
            .map(item ->
                    item.getInventoryLotId() + ":" + item.getQuantity()
            )
            .collect(Collectors.joining(","));

    String requestData =
            request.getStoreId() + "|" +
            request.getFulfillmentType() + "|" +
            request.getCustomerDeadline() + "|" +
            (request.getDeliveryAddress() == null
                    ? ""
                    : request.getDeliveryAddress().trim()) + "|" +
            itemsData;

    try {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                requestData.getBytes(StandardCharsets.UTF_8)
        );

        return HexFormat.of().formatHex(hash);

    } catch (NoSuchAlgorithmException e) {
        throw new IllegalStateException(
                "Unable to generate request fingerprint", e
        );
    }
}



}
