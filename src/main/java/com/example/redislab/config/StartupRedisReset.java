package com.example.redislab.config;

import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class StartupRedisReset implements CommandLineRunner {

    private final RedissonClient redissonClient;
    private final boolean resetOnStartup;

    public StartupRedisReset(
            RedissonClient redissonClient,
            @Value("${app.reset-on-startup:false}") boolean resetOnStartup) {
        this.redissonClient = redissonClient;
        this.resetOnStartup = resetOnStartup;
    }

    @Override
    public void run(String... args) {
        if (!resetOnStartup) {
            return;
        }

        redissonClient.getKeys().flushall();
    }
}