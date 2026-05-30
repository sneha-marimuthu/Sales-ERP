package com.saleserp.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.saleserp.inventory.dto.StockUpdateRequest;
import com.saleserp.inventory.exception.InsufficientStockException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class InventoryConcurrencyIntegrationTest {

    @Autowired
    private InventoryService inventoryService;

    @Test
    void concurrentReductionsCannotDriveInventoryNegative() throws Exception {
        long productId = 7001L;
        inventoryService.addStock(new StockUpdateRequest(productId, "MAIN", 10, "SEED"));

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Callable<Boolean> reduceSeven = () -> {
            start.await();
            try {
                inventoryService.reduceStock(new StockUpdateRequest(productId, "MAIN", 7, "CONCURRENT"));
                return true;
            } catch (InsufficientStockException ex) {
                return false;
            }
        };

        Future<Boolean> first = executor.submit(reduceSeven);
        Future<Boolean> second = executor.submit(reduceSeven);
        start.countDown();

        List<Boolean> results = List.of(first.get(), second.get());
        executor.shutdown();

        assertThat(results).containsExactlyInAnyOrder(true, false);
        assertThat(inventoryService.getStockByProduct(productId, "MAIN").availableQuantity()).isEqualTo(3);
        assertThat(inventoryService.getHistory(productId)).hasSize(2);
    }
}