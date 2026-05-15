package com.example.redislab.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

@Service
public class LeaderboardService {

    private final StringRedisTemplate redisTemplate;
    private final String leaderboardKey;

    public LeaderboardService(StringRedisTemplate redisTemplate,
                              @Value("${app.leaderboard.key}") String leaderboardKey) {
        this.redisTemplate = redisTemplate;
        this.leaderboardKey = leaderboardKey;
    }

    public void registerView(String productId) {
        redisTemplate.opsForZSet().incrementScore(leaderboardKey, productId, 1);
    }

    public Map<String, Double> getTopViewedProducts(int limit) {
        Set<ZSetOperations.TypedTuple<String>> tuples = redisTemplate.opsForZSet()
                .reverseRangeWithScores(leaderboardKey, 0, Math.max(0, limit - 1));

        Map<String, Double> result = new LinkedHashMap<>();
        if (tuples == null) {
            return result;
        }

        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            result.put(tuple.getValue(), tuple.getScore());
        }
        return result;
    }
}
