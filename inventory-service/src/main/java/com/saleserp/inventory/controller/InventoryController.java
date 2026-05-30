package com.saleserp.inventory.controller;

import com.saleserp.inventory.dto.ApiResponse;
import com.saleserp.inventory.dto.InventoryResponse;
import com.saleserp.inventory.dto.InventoryTransactionResponse;
import com.saleserp.inventory.dto.StockUpdateRequest;
import com.saleserp.inventory.service.InventoryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/add")
    public ResponseEntity<ApiResponse<InventoryResponse>> addStock(@Valid @RequestBody StockUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Stock updated", inventoryService.addStock(request)));
    }

    @PostMapping("/reduce")
    public ResponseEntity<ApiResponse<InventoryResponse>> reduceStock(@Valid @RequestBody StockUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Stock updated", inventoryService.reduceStock(request)));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<ApiResponse<InventoryResponse>> getStockByProduct(
            @PathVariable Long productId,
            @RequestParam(required = false) String warehouse
    ) {
        return ResponseEntity.ok(ApiResponse.success("Inventory fetched", inventoryService.getStockByProduct(productId, warehouse)));
    }

    @GetMapping("/history/{productId}")
    public ResponseEntity<ApiResponse<List<InventoryTransactionResponse>>> getHistory(@PathVariable Long productId) {
        return ResponseEntity.ok(ApiResponse.success("Inventory history fetched", inventoryService.getHistory(productId)));
    }
}