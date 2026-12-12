package com.gobito.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.gobito.order.entity.Order;
import com.gobito.order.entity.OrderStatus;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    // Find all orders placed by a customer
    List<Order> findByCustomerId(Long customerId);

    // Find orders received by a store
    List<Order> findByStoreId(Long storeId);

    // Find orders by their current status
    List<Order> findByStatus(OrderStatus status);

    // Find orders for a particular store and status
    List<Order> findByStoreIdAndStatus(
            Long storeId,
            OrderStatus status
    );
    List<Order> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
    Optional<Order> findByIdAndCustomerId(Long orderId, Long customerId);
    List<Order> findByStoreIdOrderByCreatedAtDesc(Long storeId);
    List<Order> findByStoreIdAndStatusOrderByCreatedAtDesc(
            Long storeId,
            OrderStatus status
    );
    Optional<Order> findByIdAndStoreId(Long orderId, Long storeId);
    @Modifying
    @Query("""
        UPDATE Order o
        SET o.status = :newStatus
        WHERE o.id = :orderId
          AND o.store.id = :storeId
          AND o.status = :currentStatus
        """)
    int updateStatusIfCurrent(
            @Param("orderId") Long orderId,
            @Param("storeId") Long storeId,
            @Param("currentStatus") OrderStatus currentStatus,
            @Param("newStatus") OrderStatus newStatus
    );
}