package com.saleserp.inventory.service;

import com.saleserp.inventory.dto.InventoryResponse;
import com.saleserp.inventory.dto.InventoryTransactionResponse;
import com.saleserp.inventory.dto.StockUpdateRequest;
import java.util.List;

public interface InventoryService {

    InventoryResponse addStock(StockUpdateRequest request);

    InventoryResponse reduceStock(StockUpdateRequest request);

    InventoryResponse getStockByProduct(Long productId, String warehouse);

    List<InventoryTransactionResponse> getHistory(Long productId);
}