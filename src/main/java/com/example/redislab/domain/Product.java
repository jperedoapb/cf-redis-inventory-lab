package com.example.redislab.domain;

import java.math.BigDecimal;
import java.io.Serializable;

public record Product(
        String id,
        String name,
        String description,
        BigDecimal price
) implements Serializable {
}
