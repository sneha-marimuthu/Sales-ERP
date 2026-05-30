package com.saleserp.inventory.mapper;

import com.saleserp.inventory.dto.InventoryResponse;
import com.saleserp.inventory.dto.InventoryTransactionResponse;
import com.saleserp.inventory.entity.Inventory;
import com.saleserp.inventory.entity.InventoryTransaction;
import org.springframework.stereotype.Component;

@Component
public class InventoryMapper {

    public InventoryResponse toResponse(Inventory inventory) {
        return new InventoryResponse(
                inventory.getId(),
                inventory.getProductId(),
                inventory.getWarehouse(),
                inventory.getQuantity(),
                inventory.getReservedQuantity(),
                inventory.availableQuantity(),
                inventory.availableQuantity(),
                inventory.getReservedQuantity(),
                inventory.getCreatedAt(),
                inventory.getUpdatedAt()
        );
    }

    public InventoryTransactionResponse toResponse(InventoryTransaction transaction) {
        return new InventoryTransactionResponse(
                transaction.getId(),
                transaction.getProductId(),
                transaction.getWarehouse(),
                transaction.getType(),
                transaction.getQuantity(),
                transaction.getReference(),
                transaction.getCreatedAt()
        );
    }
}