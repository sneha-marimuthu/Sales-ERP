package com.saleserp.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.saleserp.inventory.dto.InventoryResponse;
import com.saleserp.inventory.dto.StockUpdateRequest;
import com.saleserp.inventory.entity.Inventory;
import com.saleserp.inventory.entity.InventoryTransaction;
import com.saleserp.inventory.entity.TransactionType;
import com.saleserp.inventory.exception.InsufficientStockException;
import com.saleserp.inventory.mapper.InventoryMapper;
import com.saleserp.inventory.repository.InventoryRepository;
import com.saleserp.inventory.repository.InventoryTransactionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryServiceImplTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private InventoryTransactionRepository transactionRepository;

    private InventoryServiceImpl inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryServiceImpl(
                inventoryRepository,
                transactionRepository,
                new InventoryMapper(),
                "MAIN"
        );
    }

    @Test
    void addStockCreatesInventoryWhenMissing() {
        StockUpdateRequest request = new StockUpdateRequest(10L, null, 5, "GRN-1");
        Inventory saved = inventory(1L, 10L, "MAIN", 5, 0);
        when(inventoryRepository.findForUpdate(10L, "MAIN")).thenReturn(Optional.empty());
        when(inventoryRepository.save(any(Inventory.class))).thenReturn(saved);

        InventoryResponse response = inventoryService.addStock(request);

        assertThat(response.quantity()).isEqualTo(5);
        assertThat(response.availableQuantity()).isEqualTo(5);
        verify(transactionRepository).save(any(InventoryTransaction.class));
    }

    @Test
    void reduceStockPersistsOutTransaction() {
        StockUpdateRequest request = new StockUpdateRequest(10L, "main", 3, "ORDER-1");
        Inventory current = inventory(1L, 10L, "MAIN", 10, 2);
        Inventory saved = inventory(1L, 10L, "MAIN", 7, 2);
        when(inventoryRepository.findForUpdate(10L, "MAIN")).thenReturn(Optional.of(current));
        when(inventoryRepository.save(current)).thenReturn(saved);

        InventoryResponse response = inventoryService.reduceStock(request);

        assertThat(response.quantity()).isEqualTo(7);
        assertThat(response.availableQuantity()).isEqualTo(5);
        ArgumentCaptor<InventoryTransaction> captor = ArgumentCaptor.forClass(InventoryTransaction.class);
        verify(transactionRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(TransactionType.OUT);
        assertThat(captor.getValue().getReference()).isEqualTo("ORDER-1");
    }

    @Test
    void reduceStockRejectsInsufficientAvailableQuantity() {
        StockUpdateRequest request = new StockUpdateRequest(10L, null, 9, "ORDER-2");
        when(inventoryRepository.findForUpdate(10L, "MAIN"))
                .thenReturn(Optional.of(inventory(1L, 10L, "MAIN", 10, 2)));

        assertThatThrownBy(() -> inventoryService.reduceStock(request))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Available: 8, requested: 9");
    }

    @Test
    void historyReturnsNewestTransactionsFirst() {
        InventoryTransaction transaction = transaction(10L, TransactionType.IN, 4);
        when(transactionRepository.findByProductIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(transaction));

        assertThat(inventoryService.getHistory(10L))
                .hasSize(1)
                .first()
                .extracting("type")
                .isEqualTo(TransactionType.IN);
    }

    private Inventory inventory(Long id, Long productId, String warehouse, int quantity, int reservedQuantity) {
        Inventory inventory = new Inventory();
        inventory.setId(id);
        inventory.setProductId(productId);
        inventory.setWarehouse(warehouse);
        inventory.setQuantity(quantity);
        inventory.setReservedQuantity(reservedQuantity);
        inventory.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        inventory.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        inventory.setVersion(0L);
        return inventory;
    }

    private InventoryTransaction transaction(Long productId, TransactionType type, int quantity) {
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setId(1L);
        transaction.setProductId(productId);
        transaction.setWarehouse("MAIN");
        transaction.setType(type);
        transaction.setQuantity(quantity);
        transaction.setReference("TEST");
        transaction.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return transaction;
    }
}