package com.example.redislab.web;

import com.example.redislab.dto.ReserveRequest;
import com.example.redislab.dto.ReserveResponse;
import com.example.redislab.service.StockService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final StockService stockService;

    public ReservationController(StockService stockService) {
        this.stockService = stockService;
    }

    @PostMapping
    public ReserveResponse reserveStock(@Valid @RequestBody ReserveRequest request) {
        return stockService.reserve(request.productId(), request.quantity());
    }

    @GetMapping("/stock/{productId}")
    public long getStock(@PathVariable String productId) {
        return stockService.getCurrentStock(productId);
    }
}
