package com.example.redislab.repository;

import com.example.redislab.domain.Product;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ProductCatalog {

    private final Map<String, Product> products = Map.of(
            "P-100", new Product("P-100", "Laptop Pro 14", "Laptop para desarrollo", new BigDecimal("1499.99")),
            "P-200", new Product("P-200", "Mechanical Keyboard", "Teclado mecanico hot-swap", new BigDecimal("129.90")),
            "P-300", new Product("P-300", "4K Monitor", "Monitor 27 pulgadas", new BigDecimal("399.00")),
            "P-400", new Product("P-400", "Wireless Mouse", "Mouse ergonomico", new BigDecimal("59.50"))
    );

    public List<Product> findAll() {
        return products.values().stream().toList();
    }

    public Optional<Product> findById(String id) {
        return Optional.ofNullable(products.get(id));
    }
}
