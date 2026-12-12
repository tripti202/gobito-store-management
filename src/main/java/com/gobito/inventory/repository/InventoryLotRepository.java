

package com.gobito.inventory.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.gobito.inventory.entity.InventoryLot;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

public interface InventoryLotRepository
        extends JpaRepository<InventoryLot, Long> {

    List<InventoryLot> findByProductId(Long productId);

    Optional<InventoryLot> findByIdAndProductId(
            Long id,
            Long productId
    );

    // Customer catalogue: fetch only sellable inventory lots
    @Query("""
        SELECT lot FROM InventoryLot lot
        JOIN lot.product product
        JOIN product.store store
        WHERE store.status = 'ACTIVE'
          AND product.active = true
          AND lot.active = true
          AND lot.expiryDate >= :today
          AND lot.totalQuantity > lot.reservedQuantity
        ORDER BY lot.expiryDate ASC
        """)
    List<InventoryLot> findAvailableCatalogueLots(
            @Param("today") LocalDate today
    );
    @Modifying
    @Transactional
    @Query("""
        UPDATE InventoryLot lot
        SET lot.reservedQuantity = lot.reservedQuantity + :quantity
        WHERE lot.id = :lotId
          AND lot.active = true
          AND lot.expiryDate >= :today
          AND lot.totalQuantity - lot.reservedQuantity >= :quantity
        """)
    int reserveStock(
            @Param("lotId") Long lotId,
            @Param("quantity") Integer quantity,
            @Param("today") LocalDate today
    );
    @Modifying
    @Transactional
    @Query("""
        UPDATE InventoryLot lot
        SET lot.reservedQuantity = lot.reservedQuantity - :quantity
        WHERE lot.id = :lotId
          AND lot.reservedQuantity >= :quantity
        """)
    int releaseStock(
            @Param("lotId") Long lotId,
            @Param("quantity") Integer quantity
    );

@Modifying
@Query("""
    UPDATE InventoryLot lot
    SET lot.totalQuantity = lot.totalQuantity - :quantity,
        lot.reservedQuantity = lot.reservedQuantity - :quantity
    WHERE lot.id = :lotId
      AND lot.totalQuantity >= :quantity
      AND lot.reservedQuantity >= :quantity
    """)
int consumeReservedStock(
        @Param("lotId") Long lotId,
        @Param("quantity") Integer quantity
);

}
