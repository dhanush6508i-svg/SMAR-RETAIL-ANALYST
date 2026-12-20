package com.retailanalytics.service;

import com.retailanalytics.dto.InventoryAdjustRequest;
import com.retailanalytics.entity.InventoryTransaction;
import com.retailanalytics.entity.Product;
import com.retailanalytics.exception.ResourceNotFoundException;
import com.retailanalytics.repository.InventoryTransactionRepository;
import com.retailanalytics.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;

    public InventoryService(ProductRepository productRepository,
                            InventoryTransactionRepository inventoryTransactionRepository) {
        this.productRepository = productRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
    }

    public Map<String, Object> getInventoryOverview() {
        List<Product> all = productRepository.findAll();
        long lowStockCount = all.stream().filter(p -> p.getStockQuantity() <= p.getReorderLevel() && p.getStockQuantity() > 0).count();
        long outOfStockCount = all.stream().filter(p -> p.getStockQuantity() == 0).count();
        long healthyCount = all.size() - lowStockCount - outOfStockCount;
        long totalUnits = all.stream().mapToLong(Product::getStockQuantity).sum();

        Map<String, Object> result = new HashMap<>();
        result.put("totalSkus", all.size());
        result.put("totalUnits", totalUnits);
        result.put("healthyCount", healthyCount);
        result.put("lowStockCount", lowStockCount);
        result.put("outOfStockCount", outOfStockCount);
        result.put("products", all);
        return result;
    }

    @Transactional
    public Product adjustStock(Long productId, InventoryAdjustRequest req) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + productId));

        int prevStock = product.getStockQuantity();
        int newStock = req.getStockQuantity();
        product.setStockQuantity(newStock);
        if (req.getReorderLevel() != null) {
            product.setReorderLevel(req.getReorderLevel());
        }
        Product saved = productRepository.save(product);

        if (prevStock != newStock) {
            InventoryTransaction tx = new InventoryTransaction();
            tx.setProduct(saved);
            tx.setChangeType(newStock > prevStock ? "RESTOCK" : "ADJUSTMENT");
            tx.setQuantityChange(newStock - prevStock);
            tx.setPreviousStock(prevStock);
            tx.setNewStock(newStock);
            tx.setReferenceNote(req.getReferenceNote() != null && !req.getReferenceNote().isBlank()
                    ? req.getReferenceNote().trim() : "Manual inventory update");
            inventoryTransactionRepository.save(tx);
        }
        return saved;
    }

    public List<Map<String, Object>> getAuditTransactions() {
        return inventoryTransactionRepository.findAllWithProductOrderByRecordedAtDesc()
                .stream()
                .limit(100)
                .map(tx -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("inventoryTxId", tx.getInventoryTxId());
                    m.put("productId", tx.getProduct().getProductId());
                    m.put("sku", tx.getProduct().getSku());
                    m.put("productName", tx.getProduct().getProductName());
                    m.put("changeType", tx.getChangeType());
                    m.put("quantityChange", tx.getQuantityChange());
                    m.put("previousStock", tx.getPreviousStock());
                    m.put("newStock", tx.getNewStock());
                    m.put("referenceNote", tx.getReferenceNote());
                    m.put("recordedAt", tx.getRecordedAt());
                    return m;
                })
                .collect(Collectors.toList());
    }
}
