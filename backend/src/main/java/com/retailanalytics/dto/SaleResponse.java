package com.retailanalytics.dto;

import com.retailanalytics.entity.Sale;
import java.math.BigDecimal;
import java.time.LocalDate;

public class SaleResponse {
    private Long saleId;
    private String externalTransactionId;
    private Long productId;
    private String productSku;
    private String productName;
    private String category;
    private Long customerId;
    private String customerCode;
    private String customerName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalAmount;
    private LocalDate transactionDate;
    private String source;

    public static SaleResponse fromEntity(Sale s) {
        SaleResponse dto = new SaleResponse();
        dto.saleId = s.getSaleId();
        dto.externalTransactionId = s.getExternalTransactionId();
        dto.productId = s.getProduct().getProductId();
        dto.productSku = s.getProduct().getSku();
        dto.productName = s.getProduct().getProductName();
        dto.category = s.getProduct().getCategory();
        if (s.getCustomer() != null) {
            dto.customerId = s.getCustomer().getCustomerId();
            dto.customerCode = s.getCustomer().getCustomerCode();
            dto.customerName = s.getCustomer().getCustomerName();
        }
        dto.quantity = s.getQuantity();
        dto.unitPrice = s.getUnitPrice();
        dto.totalAmount = s.getTotalAmount();
        dto.transactionDate = s.getTransactionDate();
        dto.source = s.getSource();
        return dto;
    }

    public Long getSaleId() { return saleId; }
    public String getExternalTransactionId() { return externalTransactionId; }
    public Long getProductId() { return productId; }
    public String getProductSku() { return productSku; }
    public String getProductName() { return productName; }
    public String getCategory() { return category; }
    public Long getCustomerId() { return customerId; }
    public String getCustomerCode() { return customerCode; }
    public String getCustomerName() { return customerName; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public String getSource() { return source; }
}
