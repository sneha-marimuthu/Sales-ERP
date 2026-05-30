package com.saleserp.inventory.exception;

public class InventoryNotFoundException extends RuntimeException {

    public InventoryNotFoundException(Long productId, String warehouse) {
        super("Inventory not found for product " + productId + " in warehouse " + warehouse);
    }
}