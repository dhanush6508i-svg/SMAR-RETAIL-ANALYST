package com.retailanalytics.service;

import com.retailanalytics.dto.ProductRequest;
import com.retailanalytics.entity.InventoryTransaction;
import com.retailanalytics.entity.Product;
import com.retailanalytics.exception.BusinessValidationException;
import com.retailanalytics.exception.ResourceNotFoundException;
import com.retailanalytics.repository.InventoryTransactionRepository;
import com.retailanalytics.repository.ProductRepository;
import com.retailanalytics.repository.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;

    public ProductService(ProductRepository productRepository,
                          SaleRepository saleRepository,
                          InventoryTransactionRepository inventoryTransactionRepository) {
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
    }

    public List<Product> getAll(String search, String category) {
        String s = (search == null || search.isBlank()) ? null : search.trim();
        String c = (category == null || category.isBlank()) ? null : category.trim();
        Specification<Product> spec = (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (s != null) {
                String pattern = "%" + s.toLowerCase(java.util.Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("productName")), pattern),
                        cb.like(cb.lower(root.<String>get("sku")), pattern)));
            }
            if (c != null) {
                predicates.add(cb.equal(cb.lower(root.<String>get("category")), c.toLowerCase(java.util.Locale.ROOT)));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        return productRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "productId"));
    }

    public Product getById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + id));
    }

    public List<String> getCategories() {
        return productRepository.findAllCategories();
    }

    public List<Product> getLowStockProducts() {
        return productRepository.findLowStockProducts();
    }

    @Transactional
    public Product create(ProductRequest req) {
        String sku = req.getSku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(sku)) {
            throw new BusinessValidationException("A product with SKU '" + sku + "' already exists.");
        }

        Product p = new Product();
        p.setSku(sku);
        p.setProductName(req.getProductName().trim());
        p.setCategory(req.getCategory().trim());
        p.setPrice(req.getPrice());
        p.setStockQuantity(req.getStockQuantity());
        p.setReorderLevel(req.getReorderLevel());
        Product saved = productRepository.save(p);

        if (saved.getStockQuantity() > 0) {
            InventoryTransaction tx = new InventoryTransaction();
            tx.setProduct(saved);
            tx.setChangeType("INITIAL_STOCK");
            tx.setQuantityChange(saved.getStockQuantity());
            tx.setPreviousStock(0);
            tx.setNewStock(saved.getStockQuantity());
            tx.setReferenceNote("Product created");
            inventoryTransactionRepository.save(tx);
        }
        return saved;
    }

    @Transactional
    public Product update(Long id, ProductRequest req) {
        Product existing = getById(id);
        String newSku = req.getSku().trim().toUpperCase();
        if (!existing.getSku().equalsIgnoreCase(newSku) && productRepository.existsBySkuIgnoreCase(newSku)) {
            throw new BusinessValidationException("Another product already uses SKU '" + newSku + "'.");
        }

        int oldStock = existing.getStockQuantity();
        existing.setSku(newSku);
        existing.setProductName(req.getProductName().trim());
        existing.setCategory(req.getCategory().trim());
        existing.setPrice(req.getPrice());
        existing.setStockQuantity(req.getStockQuantity());
        existing.setReorderLevel(req.getReorderLevel());
        Product saved = productRepository.save(existing);

        if (oldStock != saved.getStockQuantity()) {
            InventoryTransaction tx = new InventoryTransaction();
            tx.setProduct(saved);
            tx.setChangeType("ADJUSTMENT");
            tx.setQuantityChange(saved.getStockQuantity() - oldStock);
            tx.setPreviousStock(oldStock);
            tx.setNewStock(saved.getStockQuantity());
            tx.setReferenceNote("Updated via Product Management");
            inventoryTransactionRepository.save(tx);
        }
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Product existing = getById(id);
        if (saleRepository.existsByProduct_ProductId(id)) {
            throw new BusinessValidationException(
                "Cannot delete product '" + existing.getProductName() + "' because historical sales records exist for it."
            );
        }
        productRepository.delete(existing);
    }
}
