package com.example.redislab.dto;

public record ReserveResponse(
        boolean reserved,
        String message,
        String productId,
        int quantity,
        long remainingStock
) {
}
