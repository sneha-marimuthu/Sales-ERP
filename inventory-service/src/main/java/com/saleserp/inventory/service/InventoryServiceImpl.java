package com.saleserp.inventory.service;

import com.saleserp.inventory.dto.InventoryResponse;
import com.saleserp.inventory.dto.InventoryTransactionResponse;
import com.saleserp.inventory.dto.StockUpdateRequest;
import com.saleserp.inventory.entity.Inventory;
import com.saleserp.inventory.entity.InventoryTransaction;
import com.saleserp.inventory.entity.TransactionType;
import com.saleserp.inventory.exception.InsufficientStockException;
import com.saleserp.inventory.exception.InventoryNotFoundException;
import com.saleserp.inventory.mapper.InventoryMapper;
import com.saleserp.inventory.repository.InventoryRepository;
import com.saleserp.inventory.repository.InventoryTransactionRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryTransactionRepository transactionRepository;
    private final InventoryMapper inventoryMapper;
    private final String defaultWarehouse;

    public InventoryServiceImpl(
            InventoryRepository inventoryRepository,
            InventoryTransactionRepository transactionRepository,
            InventoryMapper inventoryMapper,
            @Value("${app.inventory.default-warehouse}") String defaultWarehouse
    ) {
        this.inventoryRepository = inventoryRepository;
        this.transactionRepository = transactionRepository;
        this.inventoryMapper = inventoryMapper;
        this.defaultWarehouse = normalizeWarehouse(defaultWarehouse);
    }

    @Override
    public InventoryResponse addStock(StockUpdateRequest request) {
        String warehouse = resolveWarehouse(request.warehouse());
        Inventory inventory = inventoryRepository.findForUpdate(request.productId(), warehouse)
                .orElseGet(() -> newInventory(request.productId(), warehouse));

        inventory.setQuantity(inventory.getQuantity() + request.quantity());
        Inventory saved = inventoryRepository.save(inventory);
        logTransaction(request, warehouse, TransactionType.IN);
        return inventoryMapper.toResponse(saved);
    }

    @Override
    public InventoryResponse reduceStock(StockUpdateRequest request) {
        String warehouse = resolveWarehouse(request.warehouse());
        Inventory inventory = inventoryRepository.findForUpdate(request.productId(), warehouse)
                .orElseThrow(() -> new InsufficientStockException(request.productId(), warehouse, 0, request.quantity()));

        int availableStock = inventory.availableQuantity();
        if (availableStock < request.quantity()) {
            throw new InsufficientStockException(request.productId(), warehouse, availableStock, request.quantity());
        }

        inventory.setQuantity(inventory.getQuantity() - request.quantity());
        Inventory saved = inventoryRepository.save(inventory);
        logTransaction(request, warehouse, TransactionType.OUT);
        return inventoryMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InventoryResponse getStockByProduct(Long productId, String warehouse) {
        String resolvedWarehouse = resolveWarehouse(warehouse);
        Inventory inventory = inventoryRepository.findByProductIdAndWarehouseIgnoreCase(productId, resolvedWarehouse)
                .orElseThrow(() -> new InventoryNotFoundException(productId, resolvedWarehouse));
        return inventoryMapper.toResponse(inventory);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InventoryTransactionResponse> getHistory(Long productId) {
        return transactionRepository.findByProductIdOrderByCreatedAtDesc(productId)
                .stream()
                .map(inventoryMapper::toResponse)
                .toList();
    }

    private Inventory newInventory(Long productId, String warehouse) {
        Inventory inventory = new Inventory();
        inventory.setProductId(productId);
        inventory.setWarehouse(warehouse);
        inventory.setQuantity(0);
        inventory.setReservedQuantity(0);
        return inventory;
    }

    private void logTransaction(StockUpdateRequest request, String warehouse, TransactionType type) {
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setProductId(request.productId());
        transaction.setWarehouse(warehouse);
        transaction.setType(type);
        transaction.setQuantity(request.quantity());
        transaction.setReference(trimToNull(request.reference()));
        transactionRepository.save(transaction);
    }

    private String resolveWarehouse(String warehouse) {
        return StringUtils.hasText(warehouse) ? normalizeWarehouse(warehouse) : defaultWarehouse;
    }

    private String normalizeWarehouse(String warehouse) {
        return warehouse == null ? null : warehouse.trim().toUpperCase();
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}