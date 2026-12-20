package com.retailanalytics.controller;

import com.retailanalytics.dto.InventoryAdjustRequest;
import com.retailanalytics.entity.Product;
import com.retailanalytics.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        return inventoryService.getInventoryOverview();
    }

    @PatchMapping("/{productId}")
    public Product adjust(@PathVariable Long productId, @Valid @RequestBody InventoryAdjustRequest req) {
        return inventoryService.adjustStock(productId, req);
    }

    @GetMapping("/transactions")
    public List<Map<String, Object>> transactions() {
        return inventoryService.getAuditTransactions();
    }
}
