package com.retailanalytics.controller;

import com.retailanalytics.service.ForecastService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/forecast")
public class ForecastController {

    private final ForecastService forecastService;

    public ForecastController(ForecastService forecastService) {
        this.forecastService = forecastService;
    }

    @GetMapping("/{productId}")
    public Map<String, Object> getForecast(@PathVariable Long productId,
                                           @RequestParam(defaultValue = "14") int days) {
        return forecastService.forecastProductDemand(productId, days);
    }
}
