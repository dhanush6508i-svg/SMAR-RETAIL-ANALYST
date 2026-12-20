package com.retailanalytics.service;

import com.retailanalytics.dto.SaleResponse;
import com.retailanalytics.entity.Product;
import com.retailanalytics.entity.Sale;
import com.retailanalytics.repository.CustomerRepository;
import com.retailanalytics.repository.ProductRepository;
import com.retailanalytics.repository.SaleRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;

    public DashboardService(ProductRepository productRepository,
                            CustomerRepository customerRepository,
                            SaleRepository saleRepository) {
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.saleRepository = saleRepository;
    }

    public Map<String, Object> getDashboardSummary() {
        long totalProducts = productRepository.count();
        long totalCustomers = customerRepository.count();
        long totalTransactions = saleRepository.count();
        BigDecimal totalRevenue = saleRepository.sumTotalRevenue();
        Long totalStockQuantity = productRepository.sumTotalStockQuantity();
        List<Product> lowStockProducts = productRepository.findLowStockProducts();
        List<Sale> allSales = saleRepository.findAllWithRelations();

        List<SaleResponse> recentSales = allSales.stream()
                .limit(8)
                .map(SaleResponse::fromEntity)
                .collect(Collectors.toList());

        // Sales trend (daily revenue & units)
        Map<LocalDate, BigDecimal> dailyRev = new TreeMap<>();
        Map<LocalDate, Integer> dailyQty = new TreeMap<>();
        Map<String, BigDecimal> categoryRev = new HashMap<>();
        Map<String, Integer> categoryQty = new HashMap<>();

        for (Sale s : allSales) {
            dailyRev.merge(s.getTransactionDate(), s.getTotalAmount(), BigDecimal::add);
            dailyQty.merge(s.getTransactionDate(), s.getQuantity(), Integer::sum);
            String cat = s.getProduct().getCategory();
            categoryRev.merge(cat, s.getTotalAmount(), BigDecimal::add);
            categoryQty.merge(cat, s.getQuantity(), Integer::sum);
        }

        List<Map<String, Object>> salesTrend = dailyRev.entrySet().stream()
                .map(e -> {
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("date", e.getKey().toString());
                    point.put("revenue", e.getValue());
                    point.put("quantity", dailyQty.getOrDefault(e.getKey(), 0));
                    return point;
                })
                .collect(Collectors.toList());

        List<Map<String, Object>> categorySales = categoryRev.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("category", e.getKey());
                    item.put("revenue", e.getValue());
                    item.put("quantity", categoryQty.getOrDefault(e.getKey(), 0));
                    return item;
                })
                .collect(Collectors.toList());

        // Inventory overview by category
        List<Product> allProducts = productRepository.findAll();
        Map<String, Integer> invByCategory = new TreeMap<>();
        long outOfStock = 0;
        long healthy = 0;
        for (Product p : allProducts) {
            invByCategory.merge(p.getCategory(), p.getStockQuantity(), Integer::sum);
            if (p.getStockQuantity() == 0) outOfStock++;
            else if (p.getStockQuantity() > p.getReorderLevel()) healthy++;
        }

        List<Map<String, Object>> inventoryByCategory = invByCategory.entrySet().stream()
                .map(e -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("category", e.getKey());
                    item.put("stockQuantity", e.getValue());
                    return item;
                })
                .collect(Collectors.toList());

        Map<String, Object> inventoryOverview = new LinkedHashMap<>();
        inventoryOverview.put("healthyCount", healthy);
        inventoryOverview.put("lowStockCount", lowStockProducts.size());
        inventoryOverview.put("outOfStockCount", outOfStock);
        inventoryOverview.put("byCategory", inventoryByCategory);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("totalProducts", totalProducts);
        response.put("totalCustomers", totalCustomers);
        response.put("totalSalesTransactions", totalTransactions);
        response.put("totalRevenue", totalRevenue);
        response.put("totalStockQuantity", totalStockQuantity != null ? totalStockQuantity : 0L);
        response.put("lowStockCount", lowStockProducts.size());
        response.put("lowStockProducts", lowStockProducts);
        response.put("recentSales", recentSales);
        response.put("salesTrend", salesTrend);
        response.put("categorySales", categorySales);
        response.put("inventoryOverview", inventoryOverview);
        return response;
    }
}
