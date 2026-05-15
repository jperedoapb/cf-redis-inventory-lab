package com.example.redislab.service;

import com.example.redislab.domain.Product;
import com.example.redislab.repository.ProductCatalog;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService {

    private final ProductCatalog productCatalog;
    private final LeaderboardService leaderboardService;

    public ProductService(ProductCatalog productCatalog, LeaderboardService leaderboardService) {
        this.productCatalog = productCatalog;
        this.leaderboardService = leaderboardService;
    }

    public List<Product> getAllProducts() {
        return productCatalog.findAll();
    }

    @Cacheable(cacheNames = "products", key = "#id")
    public Product getProductById(String id) {
        Product product = productCatalog.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        leaderboardService.registerView(id);
        return product;
    }
}
