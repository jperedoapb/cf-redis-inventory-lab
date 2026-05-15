package com.example.redislab.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;
    private final int requestsPerMinute;
    private final DefaultRedisScript<Long> rateLimitScript;

    public RateLimitService(StringRedisTemplate redisTemplate,
                            @Value("${app.rate-limit.requests-per-minute}") int requestsPerMinute) {
        this.redisTemplate = redisTemplate;
        this.requestsPerMinute = requestsPerMinute;
        this.rateLimitScript = new DefaultRedisScript<>();
        this.rateLimitScript.setResultType(Long.class);
        this.rateLimitScript.setScriptText("""
                local current = redis.call('INCR', KEYS[1])
                if current == 1 then
                  redis.call('EXPIRE', KEYS[1], ARGV[1])
                end
                if current > tonumber(ARGV[2]) then
                  return 0
                end
                return 1
                """);
    }

    public boolean allowRequest(String apiKey) {
        String redisKey = "ratelimit:" + apiKey;
        Long result = redisTemplate.execute(rateLimitScript,
                Collections.singletonList(redisKey),
                "60",
                String.valueOf(requestsPerMinute));
        return result != null && result == 1L;
    }
}
