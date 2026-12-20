package com.retailanalytics.service;

import com.retailanalytics.dto.SaleRequest;
import com.retailanalytics.dto.SaleResponse;
import com.retailanalytics.entity.Customer;
import com.retailanalytics.entity.InventoryTransaction;
import com.retailanalytics.entity.Product;
import com.retailanalytics.entity.Sale;
import com.retailanalytics.exception.BusinessValidationException;
import com.retailanalytics.exception.ResourceNotFoundException;
import com.retailanalytics.repository.CustomerRepository;
import com.retailanalytics.repository.InventoryTransactionRepository;
import com.retailanalytics.repository.ProductRepository;
import com.retailanalytics.repository.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SaleService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final InventoryTransactionRepository inventoryTransactionRepository;

    public SaleService(SaleRepository saleRepository,
                       ProductRepository productRepository,
                       CustomerRepository customerRepository,
                       InventoryTransactionRepository inventoryTransactionRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.inventoryTransactionRepository = inventoryTransactionRepository;
    }

    public List<SaleResponse> getSales(LocalDate startDate, LocalDate endDate, Long productId, String search) {
        List<Sale> sales = saleRepository.findFilteredSales(startDate, endDate, productId);
        return sales.stream()
                .map(SaleResponse::fromEntity)
                .filter(s -> {
                    if (search == null || search.isBlank()) return true;
                    String q = search.trim().toLowerCase();
                    return (s.getProductName() != null && s.getProductName().toLowerCase().contains(q))
                            || (s.getProductSku() != null && s.getProductSku().toLowerCase().contains(q))
                            || (s.getCustomerName() != null && s.getCustomerName().toLowerCase().contains(q))
                            || (s.getExternalTransactionId() != null && s.getExternalTransactionId().toLowerCase().contains(q));
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public SaleResponse recordSale(SaleRequest req) {
        Product product = productRepository.findById(req.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + req.getProductId()));

        if (product.getStockQuantity() < req.getQuantity()) {
            throw new BusinessValidationException(
                "Insufficient stock for '" + product.getProductName() + "'. Available: "
                + product.getStockQuantity() + ", requested: " + req.getQuantity()
            );
        }

        Customer customer = null;
        if (req.getCustomerId() != null) {
            customer = customerRepository.findById(req.getCustomerId())
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found with ID: " + req.getCustomerId()));
        }

        int prevStock = product.getStockQuantity();
        int newStock = prevStock - req.getQuantity();
        product.setStockQuantity(newStock);
        productRepository.save(product);

        BigDecimal unitPrice = product.getPrice();
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(req.getQuantity()));

        Sale sale = new Sale();
        sale.setProduct(product);
        sale.setCustomer(customer);
        sale.setQuantity(req.getQuantity());
        sale.setUnitPrice(unitPrice);
        sale.setTotalAmount(totalAmount);
        sale.setTransactionDate(req.getTransactionDate());
        sale.setSource("MANUAL");
        Sale savedSale = saleRepository.save(sale);

        InventoryTransaction invTx = new InventoryTransaction();
        invTx.setProduct(product);
        invTx.setChangeType("SALE");
        invTx.setQuantityChange(-req.getQuantity());
        invTx.setPreviousStock(prevStock);
        invTx.setNewStock(newStock);
        invTx.setReferenceNote("Sale #" + savedSale.getSaleId());
        inventoryTransactionRepository.save(invTx);

        return SaleResponse.fromEntity(savedSale);
    }
}
