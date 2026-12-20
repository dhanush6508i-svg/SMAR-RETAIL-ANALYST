package com.retailanalytics.service;

import com.retailanalytics.entity.Product;
import com.retailanalytics.entity.Sale;
import com.retailanalytics.repository.ProductRepository;
import com.retailanalytics.repository.SaleRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;

    public AnalyticsService(SaleRepository saleRepository, ProductRepository productRepository) {
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
    }

    public Map<String, Object> getAnalytics(LocalDate startDate, LocalDate endDate) {
        List<Sale> sales = saleRepository.findFilteredSales(startDate, endDate, null);
        List<Product> products = productRepository.findAll();

        BigDecimal totalRevenue = sales.stream()
                .map(Sale::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalUnitsSold = sales.stream().mapToInt(Sale::getQuantity).sum();

        Map<String, BigDecimal> dailyMap = new TreeMap<>();
        Map<String, BigDecimal> weeklyMap = new TreeMap<>();
        Map<String, BigDecimal> monthlyMap = new TreeMap<>();
        Map<String, BigDecimal> categoryRevenueMap = new HashMap<>();
        Map<Long, ProductAgg> productAggMap = new HashMap<>();
        Map<Long, CustomerAgg> customerAggMap = new HashMap<>();

        WeekFields wf = WeekFields.ISO;

        for (Sale s : sales) {
            LocalDate d = s.getTransactionDate();
            dailyMap.merge(d.toString(), s.getTotalAmount(), BigDecimal::add);

            String weekKey = d.get(wf.weekBasedYear()) + "-W" + String.format("%02d", d.get(wf.weekOfWeekBasedYear()));
            weeklyMap.merge(weekKey, s.getTotalAmount(), BigDecimal::add);

            String monthKey = d.getYear() + "-" + String.format("%02d", d.getMonthValue());
            monthlyMap.merge(monthKey, s.getTotalAmount(), BigDecimal::add);

            categoryRevenueMap.merge(s.getProduct().getCategory(), s.getTotalAmount(), BigDecimal::add);

            Product p = s.getProduct();
            productAggMap.computeIfAbsent(p.getProductId(), k -> new ProductAgg(p))
                    .add(s.getQuantity(), s.getTotalAmount());

            if (s.getCustomer() != null) {
                customerAggMap.computeIfAbsent(s.getCustomer().getCustomerId(), k -> new CustomerAgg(s.getCustomer()))
                        .add(s.getQuantity(), s.getTotalAmount());
            }
        }

        List<Map<String, Object>> productSales = productAggMap.values().stream()
                .sorted(Comparator.comparing(ProductAgg::getRevenue).reversed())
                .map(ProductAgg::toMap)
                .collect(Collectors.toList());

        List<Map<String, Object>> bestSelling = productSales.stream().limit(5).collect(Collectors.toList());
        List<Map<String, Object>> leastSelling = productAggMap.values().stream()
                .sorted(Comparator.comparingInt(ProductAgg::getUnitsSold))
                .limit(5)
                .map(ProductAgg::toMap)
                .collect(Collectors.toList());

        List<Map<String, Object>> customerAnalysis = customerAggMap.values().stream()
                .sorted(Comparator.comparing(CustomerAgg::getTotalSpent).reversed())
                .limit(15)
                .map(CustomerAgg::toMap)
                .collect(Collectors.toList());

        List<Map<String, Object>> inventoryAnalysis = products.stream()
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productId", p.getProductId());
                    m.put("sku", p.getSku());
                    m.put("productName", p.getProductName());
                    m.put("category", p.getCategory());
                    m.put("stockQuantity", p.getStockQuantity());
                    m.put("reorderLevel", p.getReorderLevel());
                    m.put("stockValue", p.getPrice().multiply(BigDecimal.valueOf(p.getStockQuantity())));
                    m.put("status", p.getStockQuantity() == 0 ? "OUT_OF_STOCK"
                            : (p.getStockQuantity() <= p.getReorderLevel() ? "LOW_STOCK" : "HEALTHY"));
                    return m;
                })
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("hasData", !sales.isEmpty());
        result.put("totalRevenue", totalRevenue);
        result.put("totalTransactions", sales.size());
        result.put("totalUnitsSold", totalUnitsSold);
        result.put("dailySales", mapToList(dailyMap, "period", "revenue"));
        result.put("weeklySales", mapToList(weeklyMap, "period", "revenue"));
        result.put("monthlySales", mapToList(monthlyMap, "period", "revenue"));
        result.put("categoryRevenue", categoryRevenueMap.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(e -> Map.<String, Object>of("category", e.getKey(), "revenue", e.getValue()))
                .collect(Collectors.toList()));
        result.put("bestSellingProducts", bestSelling);
        result.put("leastSellingProducts", leastSelling);
        result.put("productSales", productSales);
        result.put("customerAnalysis", customerAnalysis);
        result.put("inventoryAnalysis", inventoryAnalysis);
        return result;
    }

    private List<Map<String, Object>> mapToList(Map<String, BigDecimal> map, String kName, String vName) {
        return map.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put(kName, e.getKey());
                    m.put(vName, e.getValue());
                    return m;
                })
                .collect(Collectors.toList());
    }

    private static class ProductAgg {
        final Long productId;
        final String sku;
        final String productName;
        final String category;
        int unitsSold = 0;
        BigDecimal revenue = BigDecimal.ZERO;

        ProductAgg(Product p) {
            this.productId = p.getProductId();
            this.sku = p.getSku();
            this.productName = p.getProductName();
            this.category = p.getCategory();
        }
        void add(int qty, BigDecimal rev) {
            this.unitsSold += qty;
            this.revenue = this.revenue.add(rev);
        }
        int getUnitsSold() { return unitsSold; }
        BigDecimal getRevenue() { return revenue; }
        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("productId", productId);
            m.put("sku", sku);
            m.put("productName", productName);
            m.put("category", category);
            m.put("unitsSold", unitsSold);
            m.put("revenue", revenue);
            return m;
        }
    }

    private static class CustomerAgg {
        final Long customerId;
        final String customerCode;
        final String customerName;
        final String city;
        int transactions = 0;
        int totalUnits = 0;
        BigDecimal totalSpent = BigDecimal.ZERO;

        CustomerAgg(com.retailanalytics.entity.Customer c) {
            this.customerId = c.getCustomerId();
            this.customerCode = c.getCustomerCode();
            this.customerName = c.getCustomerName();
            this.city = c.getCity();
        }
        void add(int qty, BigDecimal amount) {
            this.transactions++;
            this.totalUnits += qty;
            this.totalSpent = this.totalSpent.add(amount);
        }
        BigDecimal getTotalSpent() { return totalSpent; }
        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("customerId", customerId);
            m.put("customerCode", customerCode);
            m.put("customerName", customerName);
            m.put("city", city);
            m.put("transactions", transactions);
            m.put("totalUnits", totalUnits);
            m.put("totalSpent", totalSpent);
            return m;
        }
    }
}
