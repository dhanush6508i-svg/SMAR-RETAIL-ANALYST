package com.retailanalytics.service;

import com.retailanalytics.dto.ProductRequest;
import com.retailanalytics.dto.SaleRequest;
import com.retailanalytics.dto.SaleResponse;
import com.retailanalytics.entity.Product;
import com.retailanalytics.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class SaleAndProductServiceTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private SaleService saleService;

    @Test
    void shouldRejectDuplicateSku() {
        ProductRequest req = new ProductRequest();
        req.setSku("TEST-SKU-1");
        req.setProductName("Wireless Mouse");
        req.setCategory("Electronics");
        req.setPrice(new BigDecimal("799.00"));
        req.setStockQuantity(20);
        req.setReorderLevel(5);

        productService.create(req);
        assertThrows(BusinessValidationException.class, () -> productService.create(req));
    }

    @Test
    void shouldCalculateTotalAndReduceStockOnSale() {
        ProductRequest req = new ProductRequest();
        req.setSku("TEST-SKU-2");
        req.setProductName("Basmati Rice 5kg");
        req.setCategory("Groceries");
        req.setPrice(new BigDecimal("500.00"));
        req.setStockQuantity(10);
        req.setReorderLevel(3);

        Product saved = productService.create(req);

        SaleRequest saleReq = new SaleRequest();
        saleReq.setProductId(saved.getProductId());
        saleReq.setQuantity(4);
        saleReq.setTransactionDate(LocalDate.now());

        SaleResponse res = saleService.recordSale(saleReq);
        assertEquals(new BigDecimal("2000.00"), res.getTotalAmount());

        Product updated = productService.getById(saved.getProductId());
        assertEquals(6, updated.getStockQuantity());

        // Insufficient stock check
        SaleRequest overReq = new SaleRequest();
        overReq.setProductId(saved.getProductId());
        overReq.setQuantity(10);
        overReq.setTransactionDate(LocalDate.now());
        assertThrows(BusinessValidationException.class, () -> saleService.recordSale(overReq));
    }
}
