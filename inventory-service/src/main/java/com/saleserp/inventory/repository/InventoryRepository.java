package com.saleserp.inventory.repository;

import com.saleserp.inventory.entity.Inventory;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByProductIdAndWarehouseIgnoreCase(Long productId, String warehouse);

    List<Inventory> findByProductIdOrderByWarehouseAsc(Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select i from Inventory i
            where i.productId = :productId
              and lower(i.warehouse) = lower(:warehouse)
            """)
    Optional<Inventory> findForUpdate(
            @Param("productId") Long productId,
            @Param("warehouse") String warehouse
    );
}