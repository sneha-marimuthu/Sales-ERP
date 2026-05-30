package com.saleserp.order.client;

public interface InventoryServiceClient {

    InventoryResponse getInventory(Long productId, String warehouse, String authorizationHeader);

    InventoryResponse reserveStock(Long productId, String warehouse, Integer quantity, String reference, String authorizationHeader);

    InventoryResponse releaseStock(Long productId, String warehouse, Integer quantity, String reference, String authorizationHeader);
}
