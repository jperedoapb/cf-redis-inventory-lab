package com.example.redislab.service;

import com.example.redislab.dto.ReserveResponse;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Service
public class StockService {

    private static final long INITIAL_STOCK = 50;

    private final StringRedisTemplate redisTemplate;
    private final RedissonClient redissonClient;
    private final String stockKeyPrefix;

    public StockService(StringRedisTemplate redisTemplate,
                        RedissonClient redissonClient,
                        @Value("${app.stock.key-prefix}") String stockKeyPrefix) {
        this.redisTemplate = redisTemplate;
        this.redissonClient = redissonClient;
        this.stockKeyPrefix = stockKeyPrefix;
    }

    public long getCurrentStock(String productId) {
        String key = stockKey(productId);
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            redisTemplate.opsForValue().setIfAbsent(key, String.valueOf(INITIAL_STOCK), Duration.ofHours(4));
            value = redisTemplate.opsForValue().get(key);
        }
        return Long.parseLong(value == null ? String.valueOf(INITIAL_STOCK) : value);
    }

    public ReserveResponse reserve(String productId, int quantity) {
        String lockName = "lock:stock:" + productId;
        RLock lock = redissonClient.getLock(lockName);

        boolean acquired = false;
        try {
            acquired = lock.tryLock(3, 5, TimeUnit.SECONDS);
            if (!acquired) {
                return new ReserveResponse(false, "No se pudo adquirir lock para reserva", productId, quantity, getCurrentStock(productId));
            }

            long current = getCurrentStock(productId);
            if (current < quantity) {
                return new ReserveResponse(false, "Stock insuficiente", productId, quantity, current);
            }

            long updated = current - quantity;
            redisTemplate.opsForValue().set(stockKey(productId), String.valueOf(updated), Duration.ofHours(4));
            return new ReserveResponse(true, "Reserva aplicada", productId, quantity, updated);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ReserveResponse(false, "Operacion interrumpida", productId, quantity, getCurrentStock(productId));
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private String stockKey(String productId) {
        return stockKeyPrefix + productId;
    }
}
