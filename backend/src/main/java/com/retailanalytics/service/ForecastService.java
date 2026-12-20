package com.retailanalytics.service;

import com.retailanalytics.entity.Product;
import com.retailanalytics.exception.BusinessValidationException;
import com.retailanalytics.exception.ResourceNotFoundException;
import com.retailanalytics.repository.ProductRepository;
import com.retailanalytics.repository.SaleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.*;

@Service
public class ForecastService {

    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final RestTemplate restTemplate;

    @Value("${app.ml.service-url:http://localhost:8000}")
    private String mlServiceUrl;

    public ForecastService(ProductRepository productRepository,
                           SaleRepository saleRepository,
                           RestTemplate restTemplate) {
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.restTemplate = restTemplate;
    }

    public Map<String, Object> forecastProductDemand(Long productId, int days) {
        if (days < 1 || days > 90) {
            throw new BusinessValidationException("Forecast period must be between 1 and 90 days.");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with ID: " + productId));

        List<Object[]> dailyRows = saleRepository.findDailyQuantityByProduct(productId);
        List<Map<String, Object>> history = new ArrayList<>();
        for (Object[] row : dailyRows) {
            LocalDate date = (LocalDate) row[0];
            Number qty = (Number) row[1];
            Map<String, Object> pt = new LinkedHashMap<>();
            pt.put("date", date.toString());
            pt.put("quantity", qty.doubleValue());
            history.add(pt);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("product_id", product.getProductId());
        payload.put("product_name", product.getProductName());
        payload.put("sku", product.getSku());
        payload.put("current_stock", product.getStockQuantity());
        payload.put("reorder_level", product.getReorderLevel());
        payload.put("forecast_days", days);
        payload.put("history", history);

        String endpoint = mlServiceUrl.replaceAll("/+$", "") + "/api/forecast";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                    endpoint,
                    HttpMethod.POST,
                    entity,
                    new ParameterizedTypeReference<>() {}
            );
            return response.getBody();
        } catch (RestClientException ex) {
            throw new BusinessValidationException(
                "Forecasting ML service is currently unreachable (" + endpoint + "). " +
                "If deployed on Render free tier, wait 30-50 seconds for cold start and retry. Details: " + ex.getMessage()
            );
        }
    }
}
